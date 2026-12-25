# AGENTS.md

AI エージェント(Claude Code、GitHub Copilot)共通の指示。

## 進め方の確認

最初に `git config --get workflow.mode` を実行し、進め方を確かめる。

- **何も出ない: ローカル(標準)。** push、`git fetch`、PR の作成、`gh` の実行をしない。人は手元で `merge.cmd` か `merge.sh` を実行してマージする。
- **`pr`: PR。** push して PR を作る。人は GitHub でマージする。
- **ほかの値**: 作業を止めて、人に確認する。

人にマージを頼むものを、どちらの進め方でも「マージ依頼」と呼ぶ。ローカルでは `.merge-requests/` に置くまとめのファイル、PR では PR を指す。

## 必ず守ること

- マージしない。マージは人間だけが行う。`merge.cmd`、`merge.sh`、`tools/workflow/Merge.java` も実行しない。頼まれても、人に実行してもらう。
- マージ依頼は `create-pr` スキル(`.claude/skills/create-pr/SKILL.md`)の手順で作る。ローカルでも使う。手順の途中で、人がタイトルと本文を OK するまで、マージ依頼の作成も push もしない。
- `main` に直接コミット、push しない。force push をしない。
- チケットに紐づかない変更をしない。範囲外で直したい点を見つけたら、直さずに人に伝える。
- チケットを `ready` または `done` にするのは、人の了承を得てからにする。`done` は、実装のマージ依頼のタイトルと本文への OK で了承を兼ねる。
- チケットを作ったら、`ticket/` ブランチにコミットし、マージ依頼にする。`ready` のチケットを人が `main` にマージするまで、spec も ADR も実装も始めない。
- spec の要否は、着手時にチケットとリポジトリの現状を確認して提案し、人に決めてもらう。
- spec は `create-spec` スキル(`.claude/skills/create-spec/SKILL.md`)の手順で `docs/specs/` に作る。
- spec を作る場合は、それを人がマージされるまで実装を始めない。
- 複数のチケットに効く判断は、`create-adr` スキル(`.claude/skills/create-adr/SKILL.md`)の手順で `docs/adr/` に ADR として残す。採否は人が決める。
- 実装は `implement-tdd` スキル(`.claude/skills/implement-tdd/SKILL.md`)の手順で進める。人が確認一覧を OK するまで、テストも実装も書かない。

## 作業を始める前に読むもの

- 進め方、ブランチ、worktree の扱い: [docs/branch-strategy.md](docs/branch-strategy.md)
- チケットの規則と状態: [docs/tickets/README.md](docs/tickets/README.md)
- 担当するチケット: `docs/tickets/NNNN-<slug>.md`(番号はブランチ名の `NNNN`)
