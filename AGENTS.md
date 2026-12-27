# Agent guide for properties-maven-plugin

## Layout

- One module with five goals in `org.codehaus.mojo.properties`: `read-project-properties`
  (`ReadPropertiesMojo`), `write-project-properties` (`WriteProjectProperties`),
  `write-prefixed-properties` (`WritePrefixedPropertiesMojo`), `write-active-profile-properties`
  (`WriteActiveProfileProperties`), `set-system-properties` (`SetSystemPropertiesMojo`); `PropertyResolver` expands `${key:default}` references.
- `managers` holds the file formats: `JdkPropertiesManager` for `.properties` and
  `YmlPropertiesManager` for YAML.
- The site is built from `src/site/markdown`.

## Build gates

- `mvn verify` runs Spotless, Checkstyle and the unit tests. On a local build Spotless applies the
  formatting; it also reformats Markdown, so run `mvn spotless:apply` after editing the README or
  this file.
- Use the Java 8 API in main code (`mojo-parent` sets `maven.compiler.release` to 8).
- The plugin compiles against the Maven 3.9 line (`mavenVersion`) and declares a literal
  `<prerequisites><maven>3.9.0</maven>`; keep the two apart, so raising `mavenVersion` does not
  raise the prerequisite.

## Unit tests

For property precedence changes, use conflicting values and assert which value a later goal
receives.

- Unit tests use JUnit 5. File-based tests use `@TempDir`.

## Integration tests

- They live in `src/it`, one directory per test, and run with maven-invoker-plugin in the `run-its`
  profile. The plugin is installed into `target/local-repo` first, and `src/it/settings.xml`
  points the forked builds at it.
- Run a subset:

  ```shell
  mvn -B -P run-its verify -Dinvoker.test=read-project,write-active-profile
  ```
- Behavior of a single mojo, such as key filtering, encodings and the written file's header, belongs in the unit
  tests; an IT stays only where the real Maven session or plugin descriptor matters.
- Write `verify.groovy` as `assert` statements. Invoker fails a script whose last expression is
  anything other than `true` or `null`, so a trailing `list.each { }` fails the test; use a `for`
  loop.

## Dependencies

- Deliberate pins in `.github/dependabot.yml`: `maven-core`, `maven-model` and
  `maven-plugin-api` stay below 3.10.0, because the plugin baseline is the Maven 3.9.x line.

## Continuous integration and pull requests

- `.github/workflows/maven.yml` calls the shared MojoHaus verify workflow from
  `mojohaus/.github`. Branches in this repository build under the push event, so look
  at the push run for a pull request from a same-repository branch.
- Squash or rebase only. Release Drafter uses PR titles and labels, so describe the change for users.

## Documentation updates

Update affected docs in the same PR for user or contributor changes. Internal refactors need no docs.

- A new goal, parameter or default: the mojo Javadoc, which becomes the goal page, with `@since`
  set to the version in the release-drafter draft, and the goal list in `src/site/markdown/index.md`.
- New or changed usage: a section in `src/site/markdown/usage.md`. Only the first plugin snippet
  carries a version, written as `<version><!-- latest release --></version>`; the others leave it
  out, so no example goes stale.
- Update the menu in `src/site/site.xml` when pages change. Preserve published URLs.
- Keep requirements, build and release steps in `README.md`.
- Record new conventions, gates and fixtures here.

Check the result with `mvn site` and open `target/site/index.html`.
