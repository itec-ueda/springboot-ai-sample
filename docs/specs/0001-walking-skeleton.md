---
ticket: "0001"
created: 2026-12-25
---

# 0001: clone してすぐローカルで起動し、ヘルスチェックが通る Spring Boot アプリがある

チケット: [0001-walking-skeleton](../tickets/0001-walking-skeleton.md)

## 現状

- アプリのコードとビルドの設定はまだない。あるのは README、LICENSE、`docs/`、AI 用のスキルだけ。
- 制約になる ADR はない(`docs/adr/` がない)。
- 2026-12-25 時点の最新安定版は、Spring Boot 4.2.1(https://start.spring.io)と Gradle 9.9.4(https://services.gradle.org/versions/current)。
- 公式のひな形(start.spring.io、Web と Actuator)を使い捨てのフォルダで動かし、次を確かめた。環境は Windows 11、Amazon Corretto 25.0.5。
  - ビルド、テスト、起動ができる。初回のテストは、ダウンロードを含めて約1分50秒
  - 設定を足さなくても `GET /actuator/health` が 200 と `"status":"UP"` を返す
  - 公開されるのはヘルスチェックだけで、`/actuator/env` と `/actuator/info` は 404 になる

## 設計方針

公式のひな形をもとに、リポジトリの直下に Spring Boot アプリを1つ置く。ヘルスチェックは Actuator の標準機能を使い、独自の API は作らない。

| 決めたこと | 理由 | 決めた人 |
|---|---|---|
| パッケージ名は `com.example.sample` | 見本用の名前で、clone した人が置き換える前提だと伝わるため | 人 |
| Gradle の設定は Groovy(`build.gradle`)で書く | 公式のひな形の既定で、Java 開発者が見慣れているため | 人 |
| Spring Boot 4.2.1、Gradle 9.9.4(Wrapper 同梱) | 着手時点の最新安定版のため | AI |
| ビルドに使う Java を 25 に固定する(toolchain) | 別の版の JDK で気づかずにビルドするのを防ぐため | AI |
| アプリはリポジトリの直下に置く | clone した場所でそのままコマンドを実行できるため | AI |
| 依存は Web(`webmvc`)と Actuator、それぞれのテスト用だけ | ヘルスチェックに必要な最小限のため | AI |
| Actuator の公開範囲は標準のまま | ヘルスチェック以外の情報を外に見せないため | AI |
| テストはアプリを空いているポートで起動し、HTTP で確かめる | 利用者と同じ経路で確かめられ、8080 が使用中でも動くため | AI |

## 振る舞い

### 正常系

- `./gradlew bootRun`(Windows は `.\gradlew.bat bootRun`)→ ポート 8080 で起動する
- `GET /actuator/health` → 200、`{"groups":["liveness","readiness"],"status":"UP"}`
- `./gradlew test` → ヘルスチェックのテストが実行され、成功する

### 異常系

- ポート 8080 が使用中 → `Port 8080 was already in use` と表示し、起動に失敗する。別のポートを使う方法(`--args='--server.port=8081'`)を README に書く
- JDK 25 が見つからない → `Cannot find a Java installation` と表示し、ビルドに失敗する。JDK の自動ダウンロードはしない。必要な版を README に書く
- 初回にインターネットへ接続できない → Gradle や依存ライブラリを取得できず、失敗する。接続が必要なことを README に書く

## 変更する範囲

| 対象 | 変更内容 |
|---|---|
| `build.gradle`、`settings.gradle` | 追加。プロジェクト名は `springboot-ai-sample` |
| `gradlew`、`gradlew.bat`、`gradle/wrapper/` | 追加。`gradlew` には実行権限を付ける(Windows からのコミットでは付かず、macOS と Linux で実行できないため) |
| `.gitattributes` | 追加。`gradlew` は LF、`*.bat` は CRLF、`*.jar` はバイナリとして扱う |
| `.gitignore` | ビルドの出力と、IDE のファイルを追記 |
| `src/main/java/com/example/sample/SampleApplication.java` | 追加。起動クラス |
| `src/main/resources/application.yaml` | 追加。アプリ名だけを設定 |
| `src/test/java/com/example/sample/HealthEndpointTests.java` | 追加。ひな形の `contextLoads` テストは、起動の確認がこれに含まれるので置かない |
| `README.md` | 必要なもの、起動、ヘルスチェックの確認、テスト、困ったときの手順を追記 |

## 受け入れ条件の確認方法

| 条件 | 方法 | 確認する内容 |
|---|---|---|
| AC1: 手順どおりに起動する | 手動 | 新しいフォルダに clone し、Gradle のキャッシュがない状態で、README のとおりに実行して起動する |
| AC2: ヘルスチェックが 200 と UP を返す | 自動テスト、手動 | テストで確かめる。AC1 で起動したアプリにも `GET /actuator/health` を送る |
| AC3: コマンド1つで検証できる | 自動テスト | `./gradlew test` だけで AC2 のテストが実行され、成功する |

## 採らなかった案

- **自社のドメインのパッケージ名**: 社外の人が使うときに書き換えが必要なため
- **Kotlin の Gradle 設定(`build.gradle.kts`)**: Kotlin の文法に慣れが要るため
- **ヘルスチェックを自作する**: Actuator の標準機能で受け入れ条件を満たせるため
- **JDK を自動でダウンロードする**: プラグインが増え、JDK 25 を入れてもらう前提なら不要なため

## ADR の候補

- パッケージ名を `com.example.sample` にする: 作らない。コードから分かり、理由はこの spec に残るため
- Gradle の設定を Groovy で書く: 作らない。設定ファイルから分かり、理由はこの spec に残るため

## 分からなかったこと

- macOS と Linux での動作は、手元に環境がなく確認していない。AC1 の確認も Windows だけになる
