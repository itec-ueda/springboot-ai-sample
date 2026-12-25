# AGENTS.md

AI エージェント(Claude Code、GitHub Copilot)共通の指示。

## 必ず守ること

- PR をマージしない。マージは人間だけが行う。
- PR は `create-pr` スキル(`.claude/skills/create-pr/SKILL.md`)の手順で作る。手順の途中で、人がタイトルと本文を OK するまで、push も PR 作成もしない。
- `main` に直接コミット、push しない。force push をしない。
- チケットに紐づかない変更をしない。範囲外で直したい点を見つけたら、直さずに人に伝える。
- チケットを `ready` または `done` にするのは、人の了承を得てからにする。`done` は、実装の PR のタイトルと本文への OK で了承を兼ねる。
- spec の要否は、着手時にチケットとリポジトリの現状を確認して提案し、人に決めてもらう。
- spec は `create-spec` スキル(`.claude/skills/create-spec/SKILL.md`)の手順で `docs/specs/` に作る。
- spec を作る場合は、その PR がマージされるまで実装を始めない。
- 複数のチケットに効く判断は、`create-adr` スキル(`.claude/skills/create-adr/SKILL.md`)の手順で `docs/adr/` に ADR として残す。採否は人が決める。
- 実装は `implement-tdd` スキル(`.claude/skills/implement-tdd/SKILL.md`)の手順で進める。人が確認一覧を OK するまで、テストも実装も書かない。

## 作業を始める前に読むもの

- ブランチ、PR、worktree の扱い: [docs/branch-strategy.md](docs/branch-strategy.md)
- チケットの規則と状態: [docs/tickets/README.md](docs/tickets/README.md)
- 担当するチケット: `docs/tickets/NNNN-<slug>.md`(番号はブランチ名の `NNNN`)
