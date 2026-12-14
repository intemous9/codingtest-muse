# 株式会社ZAICO Android エンジニアコーディングテスト

## 概要

本プロジェクトは株式会社ZAICO（以下弊社）が、弊社に Android エンジニアを希望する方に出す課題のベースプロジェクトです。
下記の概要を詳しく読んだ上で課題を取り組んでください。

## アプリ仕様

本アプリは zaico API を利用して、在庫情報を取得・表示と作成をするアプリです。

<img src="sample/app_sample.gif" width="320">

### zaico APIの仕様と使い方

API 仕様は以下の通りです。

[zaico API Document](https://zaicodev.github.io/zaico_api_doc/)

zaicoのAPIを利用するためzaicoのアカウントを登録し、APIトークンを取得して使用してください。

[API利用に関するドキュメント](https://support.zaico.co.jp/hc/ja/articles/4406632009625-zaico-API%E3%82%92%E4%BD%BF%E3%81%A3%E3%81%A6%E5%9C%A8%E5%BA%AB%E3%83%87%E3%83%BC%E3%82%BF%E3%82%92%E6%93%8D%E4%BD%9C%E3%81%99%E3%82%8B)

ビルドしたアプリで動作確認をスムーズに行えるように、まずはzaicoから在庫登録してデータを作成してください。

[在庫登録のドキュメント](https://support.zaico.co.jp/hc/ja/articles/9425011130265--WEB-%E5%9C%A8%E5%BA%AB%E3%83%87%E3%83%BC%E3%82%BF%E3%82%92%E7%99%BB%E9%8C%B2%E3%81%99%E3%82%8B)

### 動作確認済の開発環境

- IDE：Android Studio Ladybug Feature Drop | 2024.2.2 Patch 1
- Kotlin：1.9.24
- Java：17
- Gradle：8.8.1
- minSdk：28
- targetSdk：35

※ ライブラリの利用はオープンソースのものに限ります。
※ 環境は適宜更新してください。

### アプリ動作

1. 登録されている在庫一覧の表示
2. 在庫詳細データの表示
3. 在庫データの追加・検索

## 課題取り組み方法

本プロジェクトを [**Duplicate** してください](https://help.github.com/en/github/creating-cloning-and-archiving-repositories/duplicating-a-repository)（Fork しないようにしてください。必要ならプライベートリポジトリにしても大丈夫です）。今後のコミットは全てご自身のリポジトリで行ってください。

次の選考を開始する前までに[課題](https://github.com/zaicodev/zaico_android_codingtest/issues/9)を確認・対応し、出来た所までで問題ありませんので、リポジトリのアドレスをご連絡ください。

### 生成AIの利用について

課題の取り組みにあたり、ChatGPT・Claude・GitHub Copilot などの生成AIツールを利用していただいて構いません。
利用の有無によって評価が変わることはありません。

ただし、以下の点にご注意ください。

- 提出いただいたコードは、ご自身で内容を理解し、設計や実装の意図を説明できる状態にしてください（次の選考で質問させていただく場合があります）
- 生成AIを利用した場合は、使用したツール名と用途（例：テストコードの雛形作成、リファクタリング案の検討など）を README などに簡単に記載してください

---

## 課題への対応内容

### 実装した機能

- **在庫データ作成**: 一覧画面の「＋」ボタンから追加画面を開き、タイトル（必須・最大200文字）に加えて数量・単位・保管場所・カテゴリを任意で登録できます。入力チェック（タイトル未入力、数量が数値でない／負の値）を行い、送信中の二重送信を防ぎます。作成に成功すると一覧に戻り、最新の一覧が再取得されます。
- **在庫検索**: 一覧画面の検索バーからタイトルの部分一致検索ができます（入力後300msのデバウンス付き）。
- **一覧・詳細表示の改善**: ローディング表示、空状態・エラー状態の表示を追加し、詳細画面では保管場所・カテゴリ・状態・備考も表示します。

### 設計・リファクタリング

- **MVVM化**: 画面ごとに ViewModel を分け、UI状態を `StateFlow` で公開します。ViewModel は Context や View を保持せず、`viewModelScope` で非同期処理を行います（従来の `runBlocking` / `GlobalScope` を廃止）。
- **リポジトリ層の分離（SOLID）**: API通信は `InventoryRepository` インターフェースと実装 `ZaicoInventoryRepository` に分離し、ViewModel はインターフェースにのみ依存します。テストではフェイク実装に差し替えられます。
- **null安全・例外処理**: APIレスポンスは kotlinx.serialization のDTOで型安全にパースし（従来の文字列置換による手動パースを廃止）、nullになり得る項目は nullable として扱います。`!!` や強制キャストを排除し、HTTPエラーはレスポンスの `detail` メッセージを含む例外として画面に表示します。Fragment の ViewBinding は `onDestroyView` で解放します。
- **命名の見直し**: `FirstFragment` / `SecondFragment` 等を `InventoryListFragment` / `InventoryDetailFragment` 等の役割が分かる名前に変更し、パッケージも `ui` / `data` に整理しました。一覧の DiffUtil はタイトルではなく一意なIDで同一判定します。
- **レイアウト警告の修正**: ハードコード文字列を `strings.xml` へ移し、画像・FABに `contentDescription` を追加、RecyclerView を NestedScrollView で包む構成をやめました。

### zaico 公開API v2 への移行について

ベースプロジェクトは API v1（`/api/v1/inventories`）を使っていましたが、動作確認用アカウントの組織向けAPIトークンでは v1 が `403`（「組織ユーザートークンは公開API v1ではサポートされていません」）となり、v1ドキュメントでも v2 の利用が推奨されているため、**公開API v2** に移行しました。

- 拠点一覧: `GET /api/v2/orgs/companies.json`
- 在庫一覧・検索: `GET /api/v2/orgs/companies/{company_id}/inventories.json?title=...`
- 在庫詳細: `GET /api/v2/orgs/companies/{company_id}/inventories/{id}.json`
- 在庫作成: `POST /api/v2/orgs/companies/{company_id}/inventories.json`

v2は拠点単位でURLが分かれるため、拠点IDが未設定の場合は拠点一覧APIから先頭の拠点を解決してキャッシュします。複数拠点がある場合は下記の `zaico.company.id` で明示指定できます。

APIドキュメント: https://public-docs.zaico.co.jp/public-api-v2-doc/openapi.html

### 動作確認方法

APIトークンはリポジトリに含めず、gitignore対象の `local.properties` に設定します。

```properties
sdk.dir=/path/to/Android/sdk
zaico.api.token=（zaicoのアカウント設定で確認できるAPIトークン）
# 任意: 使用する拠点を固定したい場合のみ
# zaico.company.id=123456
```

環境変数 `ZAICO_API_TOKEN` / `ZAICO_COMPANY_ID` でも設定できます。トークン未設定の場合は、画面に設定方法を含むエラーメッセージが表示されます。

動作確認用アカウントで、一覧取得・タイトル検索・詳細取得・在庫作成（タイトル／数量／単位／保管場所／カテゴリ）がAPIレベルで成功することを確認済みです。

### テスト

単体テストを追加しました。

- `ZaicoInventoryRepositoryTest`: Ktor MockEngine を使い、一覧・詳細・作成のリクエスト（パス、認証ヘッダー、クエリ、リクエストボディ）とレスポンスのパース、拠点IDのキャッシュ、APIエラー・トークン未設定時の例外を検証
- `InventoryViewModelTest`: フェイクリポジトリを使い、一覧・検索（デバウンス）・詳細・追加の成功／失敗、入力チェック、DiffUtilの同一判定を検証

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

### 生成AIの利用について（申告）

- 使用ツール: Muse（Meta）
- 用途: 課題内容とAPI仕様の調査、在庫作成機能の実装、MVVM化・null安全化などのリファクタリング案の検討と実装、単体テストの作成、本READMEの記載内容の作成
