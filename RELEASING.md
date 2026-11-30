# Releasing

Pushing a `v*` tag runs the [release workflow](.github/workflows/release.yaml). It builds the project, publishes both plugins
to the [Gradle Plugin Portal](https://plugins.gradle.org), and creates the GitHub release with the changelog.

## One-time setup

The workflow authenticates to the Plugin Portal with an API key, stored as two repository secrets.

1. Log in to [plugins.gradle.org](https://plugins.gradle.org) with the `bric3` GitHub account.
   The Portal accepts the `io.github.bric3` plugin id prefix only from this GitHub account.
2. Open the _API Keys_ tab of the account page, and generate a publishing key. The Portal shows a key and a secret.
3. Store them as repository secrets:
   ```shell
   gh auth switch --user bric3
   gh secret set GRADLE_PUBLISH_KEY --repo bric3/forbidden-apis-gradle-plugin
   gh secret set GRADLE_PUBLISH_SECRET --repo bric3/forbidden-apis-gradle-plugin
   ```

To validate the publication locally with `./gradlew publishPlugins --validate-only`, set the same values as
`gradle.publish.key` and `gradle.publish.secret` in `~/.gradle/gradle.properties`.

## Version

The [semver plugin](https://github.com/JavierSegoviaCordoba/semver-gradle-plugin), applied in `settings.gradle.kts`,
computes the version from the `v` prefixed git tags. `./gradlew :printSemver` prints it.

- A build of a clean commit carrying a release tag gets the tag version, which is how the workflow publishes `0.1.0` from `v0.1.0`.
- Builds between releases get the last tag version, the number of commits since it, and the commit hash, e.g. `0.1.0.3+1a2cd5b`.
  The hash becomes `DIRTY` when the working tree has uncommitted changes.
- `-Psemver.stage=final` bumps the version for a release, and `-Psemver.scope=major|minor|patch` selects the part to bump, `patch` by default.
  These properties also bump a tagged commit, so the release workflow doesn't pass them.
- `-Psemver.stage=snapshot` gives the next snapshot version, e.g. `0.1.1-SNAPSHOT`.
- `semver.tagPrefix=v` in `gradle.properties` selects the tags these properties bump.

## Release

From an up-to-date and clean `main`, tag and push the release:

```shell
./gradlew :pushSemverTag -Psemver.stage=final -Psemver.scope=minor
```

The task exists in every project, the `:` runs only the root one. Check the version with `:printSemver` and the same
properties first: on a dirty working tree, the version ends with `+DIRTY`. The pushed tag starts the workflow.

Without any tag, the plugin starts from `0.1.0` and a bump gives `0.1.1` or `0.2.0`. Tag the first release by hand instead:

```shell
git tag -a v0.1.0 -m v0.1.0
git push origin v0.1.0
```

The first version of each plugin waits for an approval by the Portal moderators before it's available.

## After the release

- Update the plugin version in the usage snippets of the [README](README.md).
- Portal versions can't be replaced. If the workflow fails before the `Build and publish` step completes, delete the tag
  with `git push --delete origin v0.1.0` and `git tag -d v0.1.0`, fix the problem, and tag again.
  If it fails after publishing, release the next patch version.
