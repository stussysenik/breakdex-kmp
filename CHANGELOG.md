# Changelog

All notable changes to this project will be documented in this file.
Format based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

Releases and versioning are automated via semantic-release from
[conventional commits](https://www.conventionalcommits.org); see
`memory/commit-convention.md` for the message convention.

## [Unreleased]

### Added
- Factory substrate: `DOCS/FACTORY.md` operating manual, `tasks/status.json`
  machine state, `status.sh` derived board, `verify.sh` cumulative gate suite,
  dual-log (`tasks/SESSION.json` + `tasks/session.log`), `long-horizon.sh` /
  `night.sh` launchers, and the `settle-probe.sh` live-writer gate — copied
  from the valoric/valoric-typescript working mechanism and adapted for KMP.
- Semantic-release tooling: `.releaserc.json`, `.commitlintrc.json`, and the
  `husky` commit-msg hook enforcing conventional commits.
