# Contributing

## Branching

- `main` — always releasable
- `dev` — integration branch; open PRs against `dev`
- `feature/`, `bugfix/`, `hotfix/` — short-lived branches from `dev`

## Commit style

Conventional Commits:
```
feat(filter): add X-Trace-ID response header
fix(env): guard against duplicate property source registration
docs(readme): add filter order table
```

## Local development

```bash
./gradlew build          # compile + test + jacoco report
./gradlew publishToMavenLocal   # install to ~/.m2 for local testing
```

## Tests

- Framework: JUnit 5 + Mockito (via `spring-boot-starter-test`)
- Coverage target: 80%+
- Naming: `methodName_condition_expectedBehavior()`

