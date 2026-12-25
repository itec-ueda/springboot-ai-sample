# springboot-ai-sample

以下を格納する。

- SpringBootのウォーキングスケルトン
- AI駆動開発に必要なハーネス

このリポジトリをクローンしすればSpringBootをベースとして最低限のAI駆動開発が始められる姿をゴールとする。

## 必要なもの

- JDK 25(動作確認は Amazon Corretto 25)
- 初回だけ、インターネット接続(Gradle と依存ライブラリをダウンロードするため)

Gradle は同梱の Wrapper を使うので、入れなくてよい。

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
