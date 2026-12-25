# ブランチ戦略

GitHub Flow をベースに、必要に応じて、実装の前に spec を人が確認する段階を加える。
`main` は、いつでも起動でき、テストが通る状態を保つ。

## 進め方

自分の GitHub リポジトリがなくても、手元だけで最後まで進められる。どちらで進めるかは、git の設定 `workflow.mode` で決める(理由は [ADR-0001](adr/0001-local-by-default.md))。

| | ローカル(標準) | PR |
|---|---|---|
| 設定 | なし | `git config --local workflow.mode pr` |
| マージ依頼 | 元のフォルダの `.merge-requests/` に置くまとめのファイル(git 管理外) | GitHub の PR |
| 人がマージする方法 | 元のフォルダで `.\merge.cmd`(macOS と Linux は `./merge.sh`) | GitHub の画面 |
| ブランチを切る元、比べる相手 | 手元の `main` | `origin/main` |
| push、`git fetch`、`gh` | 使わない | 使う |

- ローカルに戻すときは、`git config --local --unset workflow.mode` を実行する。
- `pr` 以外の値が入っていたら、AI は作業を止めて人に確認する。
- 以下の「マージ依頼」は、ローカルではまとめのファイル、PR では PR を指す。

## 原則

- **すべての変更をチケットに紐づける。** 誤字の修正や設定変更も例外にしない。
- すべての変更はマージ依頼を通す。`main` に直接コミット、push しない。
- **マージは人間だけが行う。** AI はマージ依頼の作成までを担う。PR のマージも、`merge.cmd` と `merge.sh` の実行も、それに代わる git でのマージと push もしない。
- マージは merge commit で行う。squash と rebase は使わない。
- force push はしない。
- 作業は worktree で行う。

## ブランチ

| ブランチ | 切る元 | マージ先 | 用途 |
|---|---|---|---|
| `feature/NNNN-<slug>` | `main` | `main` | チケットの実装 |
| `feature/NNNN-<slug>-spec` | 対応する feature | 対応する feature | 実装前の spec と ADR の作成(どちらかが必要な場合) |
| `ticket/NNNN-<slug>` | `main` | `main` | チケットの追加と見直し。そのチケットのファイルだけを変更する |

- `NNNN-<slug>` はチケットのファイル名に合わせる(例: `docs/tickets/0001-walking-skeleton.md` → `feature/0001-walking-skeleton`)。
- 末尾の `-spec` は spec 用ブランチの目印なので、チケットの slug には `spec` を含めない。
- 細かい修正は、負債返済用のチケットにまとめてよい。対象はチケットの「やること」に列挙する。
- 作業中にチケットの範囲外で直したい点を見つけたら、その場で直さず人に伝え、別のチケットで扱う。

## 流れ

状態の意味は [tickets/README.md](tickets/README.md) を参照。

1. **チケット**: `ticket/` ブランチで作成してコミットし、`draft` も含めてマージ依頼にする。人が `ready` のチケットを `main` にマージするまで、次へ進まない。
2. **feature を切る**: `main` から feature を切る。PR で進めるなら push する。
3. **spec の要否を決める**: AI がチケットとリポジトリの現状を確認し、要否を理由とともに提案する。決めるのは人。
4. **spec(必要な場合)**: feature から `-spec` を切る。spec と ADR を書き、feature へのマージ依頼を作る。
5. **spec の確認(必要な場合)**: 人が確認してマージする。マージされるまで実装を始めない。
6. **実装と検証**: feature で行う。終わったら `main` へのマージ依頼を作る。受け入れ条件をすべて確認できていれば、チケットを `done` にするコミットを含める。1つでも残っていれば `in-progress` のままにし、確認が済んだら同じマージ依頼に足す。
7. **完了**: 人がマージ依頼を確認してマージする。`done` を含むなら、マージでチケットも完了になる。
8. **片付け**: マージ済みのブランチと worktree を削除する。ローカルでは、マージのスクリプトが行う。

マージ済みかは `git grep "^status" main -- "docs/tickets/NNNN-*"` で確かめる(PR では、`git fetch` してから `origin/main` を見る)。何も出なければ未マージ、`draft` なら `ready` への変更が未マージ。

チケットは、着手後の最初のコミットで `in-progress` にする(実装前に spec か ADR を作る場合は `-spec`、どちらも作らない場合は feature)。

### spec の要否

チケットには書かず、着手するときに判断する。概要だけで切ったチケットもあり、リポジトリの状態も変わるため。

- **作る目安**: 設計の選択肢が複数ある、API やデータの形を新しく決める、影響が広い範囲に及ぶ。
- **作らない目安**: チケットの内容から直し方がほぼ決まる。誤字の修正や小さな設定変更など。

### spec の扱い

spec は `docs/specs/NNNN-<slug>.md` に置き、そのチケットに取り組んだ時点の断面として残す。

- 直せるのは、feature が `main` にマージされるまで。
- マージ後は、実装と食い違ってきても、誤字があっても直さない。変更が必要になったら新しいチケットを切り、そのチケットの spec に書く。
- 過去の spec は当時の記録として読む。現在の振る舞いは、コードとテストで確認する。

### ADR の扱い

複数のチケットに効く判断は、1件ずつ `docs/adr/NNNN-<slug>.md` に ADR として残す。番号はチケットとは別の連番で、文中では「ADR-NNNN」と書く。採否は人が決める。

書くブランチは、いつ必要になったかで決める。`implement-tdd` スキルを始めた時点から、まだコードを書いていなくても「実装中」とする。

- **実装前(spec あり)**: `-spec` で書き、spec と同じマージ依頼に入れる。
- **実装前(spec なし)**: `-spec` に ADR だけを書き、feature へのマージ依頼を作る。spec と同じく、マージされるまで実装を始めない。
- **実装中**: その判断に依存する実装を止め、人に決めてもらう。決まったら feature に ADR をコミットし、`main` へのマージ依頼に明記する。

| 状態 | 意味 | 読み方 |
|---|---|---|
| `accepted` | 採用した | 現在の制約として従う |
| `rejected` | 検討したが、どの案も採用しなかった | 検討済みの記録として読む |
| `superseded` | 新しい ADR に置き換えた | 従わず、置き換え先を読む |

`main` にマージした ADR は書き換えない。判断を変えるときは新しい ADR を作り、新旧を互いにリンクする。古い ADR で変えるのは、状態とリンクだけにする。

### 実装中に spec の誤りが見つかったら

- 軽微な修正は feature で直し、マージ依頼に明記する。
- 範囲と受け入れ条件は同じまま、設計方針だけが変わる場合は、止まって人に確認する。人が決めたら feature で spec を直して続け、マージ依頼に明記する。
- 受け入れ条件や範囲が変わる場合は、作業を止めて人に確認し、チケットを `draft` に戻す。

### 作業中に main が進んだら

feature に `main` を merge して取り込む。`-spec` で作業中なら、feature に取り込んでから、feature を `-spec` に merge する。

## worktree

- 置き場所はリポジトリ直下の `.worktrees/`(git 管理外)。
- 元のフォルダは `main` のままにして、そこでは作業しない。
- 1チケットにつき1つ作り、`-spec` と feature は同じ worktree の中で切り替える。

### ローカルの場合

```shell
# 開始(元のフォルダで実行)
git worktree add .worktrees/0001-walking-skeleton -b feature/0001-walking-skeleton main
cd .worktrees/0001-walking-skeleton

# spec(必要な場合)
git switch -c feature/0001-walking-skeleton-spec
```

人が spec をマージすると、worktree は feature に切り替わる。`main` にマージすると、ブランチと worktree は消える。消しきれなかったフォルダが表示されたら、中身を確認してから消す。

### PR の場合

```shell
# 開始(元のフォルダで実行)
git fetch
git worktree add .worktrees/0001-walking-skeleton --no-track -b feature/0001-walking-skeleton origin/main
cd .worktrees/0001-walking-skeleton
git push -u origin feature/0001-walking-skeleton

# spec(必要な場合)
git switch -c feature/0001-walking-skeleton-spec

# spec の PR がマージされたら
git switch feature/0001-walking-skeleton
git pull --ff-only
git branch -d feature/0001-walking-skeleton-spec

# 片付け(main へのマージ後、元のフォルダで実行)
git pull --ff-only
git worktree remove .worktrees/0001-walking-skeleton
git branch -d feature/0001-walking-skeleton
```

`git worktree remove` が未コミットの変更を理由に失敗したら、`--force` を付けずに中身を確認する。
