# name2skin

プレイヤー名ごとに決めたスキンを表示するプラグイン。オフラインモードの Paper 26.4.1 で動く。
スキンは Mojang の署名付きデータで保存して配るので、プレイヤー側に MOD は要らない。
詳しくは[ドキュメント](docs/README.md)を参照。

## インストール

[Releases](https://github.com/pithos-day/name2skin/releases) の `name2skin-<バージョン>.jar` を、サーバーの `plugins/` に置く。更新するときは、古い jar を消す。

ソースからビルドするときは、JDK 25 を用意し、`JAVA_HOME` に JDK の場所を指定する。

```sh
git clone https://github.com/pithos-day/name2skin.git
cd name2skin
./gradlew build
cp build/libs/name2skin-*.jar <サーバーのフォルダ>/plugins/
```

## 使い方

jar を置いてサーバーを起動すると、`plugins/name2skin/` に設定ファイルと、Minecraft のデフォルトスキン 9 人分の `skins.json` ができる。
スキンの登録は、ゲーム内かサーバーのコンソールからコマンドで行う。

| コマンド | 説明 |
| --- | --- |
| `/name2skin set <名前> <ユーザー名>` | 正規アカウントが今使っているスキンを登録する |
| `/name2skin set <名前> <PNG> [slim\|classic]` | `plugins/name2skin/images/` に置いた PNG を登録する |
| `/name2skin set <名前> <URL> [slim\|classic]` | Web 上の画像を登録する |
| `/name2skin remove <名前>` | 登録を消す |
| `/name2skin reload` | `config.yml` と `skins.json` を読み直す |

- PNG と URL の登録には、[MineSkin](https://mineskin.org) の API キーが要る。詳しくは [docs/config.md](docs/config.md#configyml)
- `slim` と `classic` は腕の太さ。詳しくは [docs/usage.md](docs/usage.md#腕の太さ)
- 使えるのは、権限 `name2skin.admin` を持つプレイヤー（既定は OP）とコンソール

例:

```sh
/name2skin set Alex jeb_             # jeb_ のスキンを Alex に付ける
/name2skin set Alex alex.png slim    # images/alex.png を付ける
/name2skin remove Alex               # Alex の登録を消す
```

## 開発

```sh
./gradlew test    # サーバーなしで動く自動テスト

# リリース: build.gradle.kts の version を上げてコミットし、同じ版のタグを push する
git tag v0.1.0 && git push origin main v0.1.0
```

## ライセンス

MIT
