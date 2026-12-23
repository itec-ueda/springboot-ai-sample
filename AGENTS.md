# AGENTS.md

AI エージェント(Claude Code、GitHub Copilot)共通の指示。

## 必ず守ること

- PR をマージしない。マージは人間だけが行う。
- `main` に直接コミット、push しない。force push をしない。
- チケットに紐づかない変更をしない。範囲外で直したい点を見つけたら、直さずに人に伝える。
- チケットを `ready` または `done` にするのは、人の了承を得てからにする。
- spec の PR がマージされるまで、実装を始めない。

## 作業を始める前に読むもの

- ブランチ、PR、worktree の扱い: [docs/branch-strategy.md](docs/branch-strategy.md)
- チケットの規則と状態: [docs/tickets/README.md](docs/tickets/README.md)
- 担当するチケット: `docs/tickets/NNNN-<slug>.md`(番号はブランチ名の `NNNN`)
