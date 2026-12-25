# ブランチ戦略

GitHub Flow をベースに、必要に応じて、実装の前に spec を人が確認する段階を加える。
`main` は、いつでも起動でき、テストが通る状態を保つ。

## 原則

- **すべての変更をチケットに紐づける。** 誤字の修正や設定変更も例外にしない。
- すべての変更は PR を通す。`main` に直接 push しない。
- **マージは人間だけが行う。** AI は PR の作成までを担い、PR のマージも、それに代わるローカルでのマージと push もしない。
- マージは merge commit で行う。squash と rebase は使わない。
- force push はしない。
- 作業は worktree で行う。

## ブランチ

| ブランチ | 切る元 | PR の宛先 | 用途 |
|---|---|---|---|
| `feature/NNNN-<slug>` | `main` | `main` | チケットの実装 |
| `feature/NNNN-<slug>-spec` | 対応する feature | 対応する feature | spec と ADR の作成(spec が必要な場合) |
| `ticket/NNNN-<slug>` | `main` | `main` | チケットの追加と見直し。そのチケットのファイルだけを変更する |

- `NNNN-<slug>` はチケットのファイル名に合わせる(例: `docs/tickets/0001-walking-skeleton.md` → `feature/0001-walking-skeleton`)。
- 末尾の `-spec` は spec 用ブランチの目印なので、チケットの slug には `spec` を含めない。
- 細かい修正は、負債返済用のチケットにまとめてよい。対象はチケットの「やること」に列挙する。
- 作業中にチケットの範囲外で直したい点を見つけたら、その場で直さず人に伝え、別のチケットで扱う。

## 流れ

状態の意味は [tickets/README.md](tickets/README.md) を参照。

1. **チケット**: `ticket/` ブランチで作成し、`main` にマージする。`ready` になるまで次へ進まない。
2. **feature を切る**: `main` から feature を切り、push する。
3. **spec の要否を決める**: AI がチケットとリポジトリの現状を確認し、要否を理由とともに提案する。決めるのは人。
4. **spec(必要な場合)**: feature から `-spec` を切る。spec と ADR を書き、feature 宛ての PR を作る。
5. **spec の確認(必要な場合)**: 人が確認してマージする。マージされるまで実装を始めない。
6. **実装と検証**: feature で行う。終わったらチケットを `review` にし、`main` 宛ての PR を作る。
7. **完了**: 人が確認して OK を出したら、AI がチケットを `done` に変えるコミットだけを push する。その後、人がマージする。
8. **片付け**: マージ済みのブランチと worktree を削除する。

チケットは、着手後の最初のコミットで `in-progress` にする(spec を作る場合は `-spec`、作らない場合は feature)。

### spec の要否

チケットには書かず、着手するときに判断する。概要だけで切ったチケットもあり、リポジトリの状態も変わるため。

- **作る目安**: 設計の選択肢が複数ある、API やデータの形を新しく決める、影響が広い範囲に及ぶ。
- **作らない目安**: チケットの内容から直し方がほぼ決まる。誤字の修正や小さな設定変更など。

### spec の扱い

spec は、そのチケットに取り組んだ時点の断面として残す。

- 直せるのは、feature が `main` にマージされるまで。
- マージ後は、実装と食い違ってきても、誤字があっても直さない。変更が必要になったら新しいチケットを切り、そのチケットの spec に書く。
- 過去の spec は当時の記録として読む。現在の振る舞いは、コードとテストで確認する。

### 実装中に spec の誤りが見つかったら

- 軽微な修正は feature で直し、PR に明記する。
- 範囲と受け入れ条件は同じまま、設計方針だけが変わる場合は、止まって人に確認する。人が決めたら feature で spec を直して続け、PR に明記する。
- 受け入れ条件や範囲が変わる場合は、作業を止めて人に確認し、チケットを `draft` に戻す。

### 作業中に main が進んだら

feature に `main` を merge して取り込む。`-spec` で作業中なら、feature に取り込んでから、feature を `-spec` に merge する。

## worktree

- 置き場所はリポジトリ直下の `.worktrees/`(git 管理外)。
- 元のフォルダは `main` のままにして、そこでは作業しない。
- 1チケットにつき1つ作り、`-spec` と feature は同じ worktree の中で切り替える。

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
