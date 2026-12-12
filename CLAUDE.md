# Instructions for Claude

Native Android app (Kotlin, Jetpack Compose) for chimney sweeping, the mobile client of the back end of
[ramonage-web](https://github.com/gbetton/ramonage-web). The full rules are in [CONTRIBUTING.md](CONTRIBUTING.md)
and [README.md](README.md); follow them on every change. The essentials:

## Workflow for every change

A change that affects features (new or changed user-visible behavior, a bug fix, or a dependency or toolchain
upgrade, which can break features) needs a GitHub issue. Other changes (refactoring, tooling, documentation,
tests) may be made without an issue: skip the issue-related steps below.

1. If there is an issue, read it live with `gh issue view <n>`. Never save issues to local files: they can change.
   When you create one with `gh issue create`, follow the sections of the matching template in
   `.github/ISSUE_TEMPLATE/` and add it to the "Ramonage" project: `gh` does not apply issue forms.
   A feature's summary is a user story: "As <user>, I want to <action>, in order to <goal>".
2. Work only on an issue whose status is "Ready" in the "Ramonage" project (CONTRIBUTING.md), even when asked for
   "the next issue": check it live with `gh issue view <n> --json projectItems`. An issue you have just created is
   not "Ready": tell the user, and start once they have moved it.
3. Start from an up-to-date `main`: `git fetch origin && git switch -c <type>/<n>-<short-description> origin/main`
   (`type`: feature, fix, chore, docs, refactor, test; drop `<n>-` without an issue). Never commit on `main`.
4. Make small, focused commits. Each one must build and pass the checks on its own. Its message follows
   [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/), as detailed in CONTRIBUTING.md,
   and with an issue, its summary line ends with `(#<n>)`.
5. Before each commit, run `scripts/check.sh --format`.
6. Before opening a pull request that changes the app, have the user test it on an emulator or a device, against
   the local back end, and say what to check. Open the pull request only once the user confirms it works.
7. Rebase on `origin/main` before pushing, then open a pull request with `gh pr create` that fills in
   `.github/pull_request_template.md`.
8. Review comments: never add new commits for them. Fold each change into the commit it belongs to
   (`git commit --fixup=<sha>` + `git rebase -i --autosquash origin/main`), rerun the checks on every rewritten
   commit (`git rebase --exec 'scripts/check.sh' origin/main`), then `git push --force-with-lease`.
9. Never merge a pull request yourself: the user merges it with "Rebase and merge".

## API

The API client is generated from `api/openapi.yaml` of ramonage-web, at the commit set by `ramonage.api.commit`
in `gradle.properties`. An API change is made in ramonage-web first; then move `ramonage.api.commit` to it.

## User interface choices

For every new screen, component or visual element, and for every change to an existing one (icon, colors, layout,
wording, images, and so on), propose several options to the user before implementing it, and wait for their
choice. Record the decision in the description of the related GitHub issue, in a `## User interface choices`
section (read it live with `gh issue view <n> --json body`, save it with `gh issue edit <n> --body-file <file>`):
the option chosen, the rejected alternatives, and the proposals.

## User guide

The [user guide](README.md#user-guide) in README.md describes the main features, with screenshots and without the
error cases. Keep it up to date in the same pull request as any change to a feature or to the user interface:

- update its text: new or changed features, labels, behaviors;
- take the screenshots again with `./gradlew :app:recordRoborazziDebug --tests '*UserGuideScreenshots'` (add one to
  `UserGuideScreenshots.kt` for a new screen), and look at them before committing;
- use made-up data only, never a real customer or account.

## Outdated versions

When a build, CI run or tool reports an outdated version, create a GitHub issue for the upgrade, then implement it
on its own branch and pull request.

## Technical decisions

The stack is recorded in [README.md](README.md#technical-decisions). For any decision not recorded there
(libraries, tools, architecture, tests...), do not pick on your own: propose options with their trade-offs and
wait for the user's choice, then record it there.

## Code

- Organize code by feature (`feature/<name>/`); UI code goes through a `ViewModel` and a repository, never the
  network directly.
- No hard-coded user-facing strings (`strings.xml`), and a comment explaining every suppressed rule.
- Add or update tests with every change.
- Never commit secrets, `local.properties` or signing keys.
