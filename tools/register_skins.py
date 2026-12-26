# /// script
# requires-python = ">=3.12"
# dependencies = ["requests>=2.32"]
# ///
"""スキン目録の PNG を MineSkin に登録し、名前ごとの value / signature を JSON に保存する。

使い方:
    uv run tools/register_skins.py <catalog.md> <skins.json> --key-file <APIキーのファイル>

登録済みの名前はスキップするので、途中で止まっても同じコマンドで再開できる。
"""

import argparse
import json
import os
import re
import signal
import subprocess
import sys
import time
import unicodedata
from pathlib import Path

import requests

API = "https://api.mineskin.org/v2"
USER_AGENT = "name2skin/1.0"
VISIBILITY = "unlisted"
VARIANTS = {"slim": "slim", "wide": "classic"}
MAX_ATTEMPTS = 5
JOB_TIMEOUT_SECONDS = 180
MAX_RATE_LIMIT_WAIT_SECONDS = 120
ROW = re.compile(r"^\| !\[.*?\| \*\*(?P<name>[^*]+)\*\*.*\]\((?P<path>[^)]+\.png)\) \|$")


class SkinError(Exception):
    """1 件だけの失敗。残りの登録は続ける。"""


class AbortError(Exception):
    """API キーや時間あたりの上限の問題。続けても全件失敗するので中断する。"""


def player_name(name: str) -> str:
    """アクセント記号を外し、プレイヤー名として使える形にする。"""
    decomposed = unicodedata.normalize("NFKD", name)
    ascii_name = "".join(c for c in decomposed if not unicodedata.combining(c))
    if not re.fullmatch(r"[A-Za-z0-9_]{1,16}", ascii_name):
        raise ValueError(f"プレイヤー名に使えません: {name}")
    return ascii_name


def read_catalog(catalog: Path) -> list[tuple[str, Path, str]]:
    entries = []
    for line in catalog.read_text(encoding="utf-8").splitlines():
        if match := ROW.match(line):
            png = catalog.parent / match["path"]
            entries.append((player_name(match["name"]), png, VARIANTS[png.parent.name]))
    names = {name.lower() for name, _, _ in entries}
    if len(names) != len(entries):
        raise ValueError("目録の名前が重複しています")
    return entries


def save(output: Path, skins: dict) -> None:
    temporary = output.with_suffix(".tmp")
    temporary.write_text(json.dumps(skins, indent=2) + "\n", encoding="utf-8")
    os.replace(temporary, output)


def wait_seconds(response: requests.Response, body: dict) -> float:
    relative_ms = body.get("rateLimit", {}).get("next", {}).get("relative", 0)
    retry_after = response.headers.get("Retry-After", "0")
    return max(relative_ms / 1000, float(retry_after) if retry_after.isdigit() else 0)


def call(session: requests.Session, method: str, url: str, **kwargs) -> tuple[dict, float]:
    """API を呼び、レスポンスと次のリクエストまでの待ち秒数を返す。"""
    reason = ""
    for attempt in range(1, MAX_ATTEMPTS + 1):
        try:
            response = session.request(method, url, timeout=60, **kwargs)
        except requests.RequestException as error:
            reason = type(error).__name__
            time.sleep(2**attempt)
            continue
        try:
            body = response.json()
        except ValueError:
            body = {}
        if response.ok:
            return body, wait_seconds(response, body)
        reason = f"HTTP {response.status_code} {json.dumps(body.get('errors', []))[:300]}"
        if response.status_code in (401, 403):
            raise AbortError(reason)
        if response.status_code != 429 and response.status_code < 500:
            raise SkinError(reason)
        wait = wait_seconds(response, body)
        if wait > MAX_RATE_LIMIT_WAIT_SECONDS:
            raise AbortError(f"上限に達しました。{wait / 60:.0f} 分後に再実行してください: {reason}")
        time.sleep(max(wait, 2**attempt))
    raise SkinError(f"{MAX_ATTEMPTS} 回失敗: {reason}")


def register(session: requests.Session, name: str, png: Path, variant: str) -> tuple[dict, float]:
    body, delay = call(
        session,
        "POST",
        f"{API}/queue",
        data={"name": name, "variant": variant, "visibility": VISIBILITY},
        files={"file": (png.name, png.read_bytes(), "image/png")},
    )
    deadline = time.monotonic() + JOB_TIMEOUT_SECONDS
    while "skin" not in body:
        job = body["job"]
        if job["status"] == "failed":
            raise SkinError(f"生成に失敗: {json.dumps(body.get('errors', []))[:300]}")
        if time.monotonic() > deadline:
            raise SkinError(f"生成が終わりません: {job['status']}")
        time.sleep(1.5)
        body, _ = call(session, "GET", f"{API}/queue/{job['id']}")

    skin = body["skin"]
    if skin["visibility"] != VISIBILITY:
        raise SkinError(f"visibility が {skin['visibility']} になりました")
    if skin["variant"] != variant:
        raise SkinError(f"variant が {skin['variant']} になりました")
    return skin, delay


def progctl(task: str | None, *args: str) -> None:
    if task:
        subprocess.run(["progctl", args[0], task, *args[1:]], check=False)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("catalog", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--key-file", type=Path, required=True)
    parser.add_argument("--limit", type=int, help="この件数だけ登録する")
    parser.add_argument("--progctl", metavar="ID", help="進捗を記録する progctl の id")
    args = parser.parse_args()

    signal.signal(signal.SIGTERM, lambda *_: sys.exit(1))
    failed = 0
    try:
        skins = json.loads(args.output.read_text()) if args.output.exists() else {}
        pending = [entry for entry in read_catalog(args.catalog) if entry[0] not in skins]
        session = requests.Session()
        session.headers["User-Agent"] = USER_AGENT
        session.headers["Authorization"] = f"Bearer {args.key_file.read_text().strip()}"

        for name, png, variant in pending[: args.limit]:
            delay = 0.0
            try:
                skin, delay = register(session, name, png, variant)
                data = skin["texture"]["data"]
                skins[name] = {"value": data["value"], "signature": data["signature"]}
                save(args.output, skins)
                message = name
                print(f"ok {name} {skin['uuid']} duplicate={skin['duplicate']}", flush=True)
            except SkinError as error:
                failed += 1
                message = f"失敗: {name}"
                print(f"{message}: {error}", file=sys.stderr)
            progctl(args.progctl, "update", "--inc", "1", "--message", message)
            time.sleep(delay)
    except BaseException as error:
        progctl(args.progctl, "finish", "--status", "fail", "--message", type(error).__name__)
        if isinstance(error, AbortError):
            print(f"中断: {error}", file=sys.stderr)
            return 2
        raise
    if failed:
        progctl(args.progctl, "finish", "--status", "fail", "--message", f"{failed} 件失敗")
        return 1
    progctl(args.progctl, "finish", "--message", "完了")
    return 0


if __name__ == "__main__":
    sys.exit(main())
