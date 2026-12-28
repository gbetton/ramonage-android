# Instructions for Claude

Native Android app (Kotlin, Jetpack Compose) for chimney sweeping, the mobile client of the back end of
[ramonage-web](https://github.com/gbetton/ramonage-web). The full rules are in [CONTRIBUTING.md](CONTRIBUTING.md)
and [README.md](README.md); follow them on every change. The essentials:

## Working with the user

- Write chat replies in French. Code, commits, pull requests, issues and the README stay in English.
- Words the user uses as commands:
  - "next": take the ramonage-android issue that is highest among the "Ready" ones on the board of the "Ramonage"
    project. Read the order live (issues are added and moved between two "next"), from the project's items ordered by
    `POSITION` with `gh api graphql`: `gh issue list` does not give it. Skip Renovate's "Dependency Dashboard", which
    is not an issue to work on. If no issue is Ready, say so. The user may also name an issue ("fais le ticket 47").
  - "comment": handle the review threads of the open pull request (step 9 below), then reply to each and resolve it.
- Each issue starts from a fresh context, to save tokens: Claude cannot clear its own context, so once the pull
  request of an issue is merged, end the reply by asking the user to type `/clear`, then the next issue. Everything
  a new session needs is in this repository and the issues, never only in the conversation.
- Put every link (mockups, pull request...) in a chat message. Never ask a question that needs a link in a question
  dialog: the dialog hides the text written before it. Ask in plain text, with the link, and wait for the answer.
- No workarounds: fix the cause of a problem. When it comes from outside (a hosted service, a rate limit, a tool's
  quirk), do not patch around it in the code or the configuration: wait, or propose a clean, lasting option and let
  the user choose.
- Commands the user runs by hand must work in zsh (`read -rs "v?Prompt: "`, not the bash-only `read -rsp`). Say
  plainly which `<placeholders>` to replace.
- Never ask the user to paste a secret in the chat. When reading `local.properties` or ramonage-web's
  `config/application-local.yaml`, mask their values.
- The user's phone: touch it only when asked. Each install needs the user's explicit go ("installe sur mon tel"),
  even after an earlier one; then `adb reverse tcp:8080 tcp:8080` for "Ramonage local". Read only this app's logs
  (`adb logcat --pid=$(adb shell pidof com.gbetton.ramonage.debug)`, or the `GoogleSignIn` tag), never the rest.
- ramonage-web is read-only from here: never change its files. Create a ramonage-web issue only when the user asks
  for one (for example for an API the app needs).
- The app and the web app follow the same rules (search, sorting, validation...): when the web does something, do it
  the same way, or ask.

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
   Set the issue's status to "In progress" in the "Ramonage" project (`gh project item-edit`).
   The Claude session's title must be the issue's title. Claude cannot rename its own session: as soon as the issue
   is known, give the user the line to paste, filled in with the exact title: `/rename <issue title>`.
4. Make small, focused commits. Each one must build and pass the checks on its own. Its message follows
   [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/), as detailed in CONTRIBUTING.md,
   and with an issue, its summary line ends with `(#<n>)`; the whole summary line stays within 72 characters
   (`scripts/check-commit-messages.sh`, run by CI).
5. Before each commit, run `scripts/check.sh --format`.
6. Before opening a pull request that changes the app, have the user test it on an emulator or a device, against
   the local back end (`./gradlew installDebug`, "Ramonage local"), and say what to check. Open the pull request
   only once the user confirms it works ("Parfait, ouvre la PR"); if they report a problem, fix it in the relevant
   commit and ask again.
7. Rebase on `origin/main` before pushing, then open a pull request with `gh pr create` that fills in
   `.github/pull_request_template.md`: `Closes #<n>` (or `None` without an issue), what changed, and how to test it.
   Then set the issue's status to "In review" in the project.
8. After opening a pull request or pushing to one, wait 3 minutes, then for CI, then read the unresolved review
   threads and the last review comment, and handle them without being asked; repeat after each push until no new
   thread comes.
9. Review comments: never add new commits for them. Fold each change into the commit it belongs to
   (`git commit --fixup=<sha>` + `git rebase -i --autosquash origin/main`), rerun the checks on every rewritten
   commit (`git rebase --exec 'scripts/check.sh' origin/main`), then `git push --force-with-lease` (never a plain
   `--force`, never on `main`). In a linked git worktree, do not use `git rebase --exec`: the script tests would
   write to the shared `.git/config`; check each commit with `git switch --detach <sha> && scripts/check.sh`
   instead. Reply to each thread with what changed, then resolve it.
10. Never merge a pull request yourself: the user merges it with "Rebase and merge". Then ask for `/clear` (see
    above).

## API

The API client is generated from `api/openapi.yaml` of ramonage-web, at the commit set by `ramonage.api.commit`
in `gradle.properties`. An API change is made in ramonage-web first; once it is merged, move `ramonage.api.commit` to
a commit of ramonage-web's `main`, never of an open pull request.

## User interface choices

For every new screen, component or visual element, and for every change to an existing one (icon, colors, layout,
wording, images, and so on), propose several options to the user before implementing it, and wait for their
choice. Do not pick a design on your own, even for a small change. Show the options as real mockups, not ASCII
drawings: an artifact page on claude.ai, with the app's colors and fonts and one phone-sized artboard per option,
linked in a chat message as above, with a recommendation. A request that is not part of the current issue is not
added to it: say so, and leave it for another issue if the user wants one. Record the decision in the description
of the related GitHub issue, in a `## User interface choices` section (read it live with
`gh issue view <n> --json body`, save it with `gh issue edit <n> --body-file <file>`): the option chosen, the
rejected alternatives, and the proposals.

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
