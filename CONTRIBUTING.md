# Contributing

1. Set the project up as described in the [README](README.md#getting-started).
2. Read [AGENTS.md](AGENTS.md) and the one in the service folder you want to change. They hold the
   rules for people as well as for coding agents.
3. Create a branch from `main`: `feature/...`, `fix/...` or `docs/...`.
4. If an API changes, change its contract in [docs/contracts](docs/contracts) first.
5. Add or update tests and run them; see [Testing](README.md#testing).
6. Use conventional commits, for example `feat(backend): add login endpoint`.
7. Open a pull request and fill in the template. CI must pass before it is merged.

Never commit API keys, passwords or personal documents.
