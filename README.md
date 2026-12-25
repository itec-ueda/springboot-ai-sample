# springboot-ai-sample

clone すれば、Spring Boot をベースに AI 駆動開発を始められるサンプル。次の2つが入っている。

- Spring Boot のウォーキングスケルトン(起動とヘルスチェックだけの、最小のアプリ)
- AI と開発を進めるためのルールとスキル(AI に渡す作業手順)

## 必要なもの

- JDK 25(動作確認は Amazon Corretto 25)
- git 2.38 以降
- Claude Code か GitHub Copilot(動作確認は Claude Code)
- 初回だけ、インターネット接続(Gradle と依存ライブラリをダウンロードするため)

Gradle は同梱の Wrapper を使うので、入れなくてよい。
GitHub のリポジトリは、なくてもよい。手元だけで最後まで進められる。

## AI と開発を進める

このフォルダで Claude Code か GitHub Copilot のエージェントを開き、次のように話しかける。

> 始めたい

準備ができているかを AI が確かめ、進め方を案内する。その後は、次の順で進める。

| 段階 | 話しかけ方の例 | AI がすること | 自分で決めること |
|---|---|---|---|
| 1. チケット | 「チケットを作りたい」 | 質問しながら、下書きを作る | 目的、やること、やらないこと、受け入れ条件 |
| 2. 設計(必要なとき) | 「spec を作って」 | 現状を調べ、設計案を示す | spec を作るかどうか、どの案にするか |
| 3. 実装 | 「実装を始めて」 | 確認一覧を示し、OK の後にテストと実装を書く | 何を確かめれば完成とするか |
| 4. マージ | 「マージできるようにして」 | 変更のまとめと確認結果を示す | 取り込んでよいか |

チケットと spec も、作るたびに4の手順でマージしてから次へ進む。

マージは AI ではなく、自分で行う。clone したフォルダで次を実行すると、マージ待ちの変更が番号付きで並ぶ。番号を選び、内容を確かめてから `y` を入力する。

```shell
# Windows(PowerShell)
.\merge.cmd

# macOS、Linux
./merge.sh
```

GitHub の PR で進めることもできる。「始めたい」と話しかけたときに選ぶ。その場合は、GitHub の画面でマージする。

### うまく進めるために

- 分からないことは、その場で AI に聞いてよい。
- 案が思っていたものと違えば、OK せずに、直したい点を伝える。
- 「やらないこと」を決めておく。書いていないことは、AI が推測で補うことがある。

細かいルールは、次にある。

- ブランチとマージ: [docs/branch-strategy.md](docs/branch-strategy.md)
- チケット: [docs/tickets/README.md](docs/tickets/README.md)
- AI への指示: [AGENTS.md](AGENTS.md)

## 起動する

リポジトリの直下で実行する。初回はダウンロードに数分かかることがある。

```shell
# Windows(PowerShell)
.\gradlew.bat bootRun

# macOS、Linux
./gradlew bootRun
```

`Started SampleApplication` と表示されたら起動している。止めるときは `Ctrl+C` を押す。

## 動いていることを確かめる

起動したまま、別のターミナルで実行する。ブラウザーで http://localhost:8080/actuator/health を開いてもよい。

```shell
# Windows(PowerShell)
curl.exe -i http://localhost:8080/actuator/health

# macOS、Linux
curl -i http://localhost:8080/actuator/health
```

200 と `"status":"UP"` が返れば成功。

## テストする

アプリを起動していなくても実行できる。

```shell
# Windows(PowerShell)
.\gradlew.bat test

# macOS、Linux
./gradlew test
```

## 困ったとき

| 表示 | 原因と対処 |
|---|---|
| `Port 8080 was already in use` | 8080 番を別のアプリが使っている。そのアプリを止めるか、`.\gradlew.bat bootRun --args='--server.port=8081'` のように別のポートで起動する(macOS と Linux は `./gradlew`) |
| `Cannot find a Java installation` | JDK 25 が見つからない。JDK 25 を入れ、`JAVA_HOME` をその場所に設定する |
| 初回にダウンロードで失敗する | インターネットに接続できているか確かめる。社内ネットワークでは、プロキシの設定が必要なことがある |
