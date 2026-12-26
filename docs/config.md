# 設定

README の「使い方」の続き。どちらのファイルも `plugins/name2skin/` にあり、なければサーバーの起動時に作る。書き換えたら `/name2skin reload` で読み直す。

## config.yml

| 項目 | 既定値 | 内容 |
| --- | --- | --- |
| `mineskin.api-key` | 空 | PNG と URL の登録に使う API キー。[MineSkin のアカウントページ](https://account.mineskin.org/keys)で作る |
| `mineskin.visibility` | `unlisted` | MineSkin での公開範囲。`public`、`unlisted`、`private` のどれか |

- API キーが空でも、ユーザー名での登録と、`skins.json` にあるスキンの表示は使える
- API キーは平文で保存される。`config.yml` を他の人に渡したり、公開したりしない
- `unlisted` は、MineSkin の一覧に載せない。`private` は、MineSkin の有料プランが必要な場合がある
- 公開範囲で変わるのは、MineSkin での見え方だけ。画像は Mojang のサーバーに置かれ、URL を知っていれば誰でも見られる

## skins.json

プレイヤー名をキーにして、スキンの署名付きデータを並べる。コマンドで登録した内容もここに保存する。

```json
{
  "Alex": {
    "value": "ewogICJ0aW1lc3RhbXAi...",
    "signature": "Kx3f..."
  }
}
```

- `value` と `signature` は Mojang が発行した組なので、書き換えると表示されなくなる。腕の太さも `value` に含まれる
- 名前の大文字と小文字は区別しない。大文字と小文字だけが違う名前が 2 つあれば、先に書いた方を使う
- 壊れたエントリは、理由をログに出して無視する。ほかの名前には影響しない
- ファイル全体が JSON として壊れていれば、`reload` は失敗し、読み込み済みのスキンを使い続ける。起動時なら、誰にもスキンを付けない
