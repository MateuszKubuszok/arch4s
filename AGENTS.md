# arch4s

An ArchUnit-style architecture testing library for Scala 3. Instead of scanning JVM
bytecode (ArchUnit's ASM approach), it reads `.tasty` files with `TastyInspector`,
which gives exact type information and works for code compiled by any Scala 3
backend (JVM, Scala.js, Scala Native all emit `.tasty`; the inspector itself runs
on the JVM in tests).

## Layout

Multi-module sbt build (mirrors TNG/ArchUnit's separation):

```
core/       arch4s-core       backend-agnostic model: ScalaClasses, ScalaClass, Member, Dependency, PackagePattern
lang/       arch4s-lang       ArchRule, EvaluationResult, Violation + the rule DSL
importer/   arch4s-importer   TastyImporter: .tasty files (dirs/jars) -> core model, via scala3-tasty-inspector
library/    arch4s-library    ready-made rules: Slices.noPackageCycles, Architectures.layeredArchitecture
example/    arch4s-example    demo app + munit ArchitectureTest running rules against its own .tasty
```

## Code guidelines

- Scala 3.9.0 only, idiomatic Scala 3. Scala already has functions, so do not port
  ArchUnit's Java wrapper types (`ChainableFunction`, `DescribedPredicate`, ...):
  `ArchRule` is a case class holding a plain `ScalaClasses => EvaluationResult`
  function (composable with `andThen`/`compose`) plus extension methods
  (`rule(classes)`, `check`, `and`, `or`, `as`); `ClassSelector` holds a plain
  `ScalaClass => Boolean` and combines with `Function1.and`/`or`.
- Rule DSL uses context functions and braceless syntax (no `_.` lambdas):

  ```scala
  import arch4s.lang.*

  val rule = classes.should:
    inPackage("com.myapp..web"):
      not(access(classes inPackage "com.myapp..infra"))
      access(classes inPackage "com.myapp..service")

  rule.check(importedClasses)
  ```

  The DSL verbs (`inPackage`, `access`, `not`) are top-level defs with a
  `using RuleScope` parameter filled by the `should` block's context function -
  that is what makes them callable bare inside the block. Braces form works too.
- Rules run test-framework style (no sbt plugin): tests import the compiled
  `.tasty` via `TastyImporter.importSystemProperty(...)` and call `rule.check(...)`.
  The build passes the class directory as a system property and forks the test JVM
  (see `Test / javaOptions` in build.sbt). `scala3-compiler` must be on the test
  runtime classpath for `TastyInspector` (the importer module declares it).
- Tests use munit. The importer must run with the same Scala 3 version that produced
  the `.tasty` files (pinned via `scalaVersion`).
- No per-file license headers (the LICENSE file covers the repo). Package `arch4s.*`
  for library modules (`com.example.*` in example/).
- Keep the importer the only backend-specific module; core/lang/library must not
  depend on `scala.quoted`.

## Build / publishing conventions (sbt-kubuszok)

- sbt 2.1.2 + sbt-kubuszok 0.2.6 (`project/plugins.sbt`). Do not re-add plugins it
  bundles (sbt-git, sbt-scalafmt, sbt-scoverage, sbt-pgp, sbt-mima, sbt-ide-settings,
  sbt-scalajs, sbt-scala-native, sbt-commandmatrix). Details: `sbt-kubuszok-setup`
  skill from the `kubuszok/agent-skills` marketplace.
- Versioning comes from git tags (sbt-git): a tag on HEAD = release, otherwise
  SNAPSHOT. Release with `sbt ci-release` (never add a custom `ci-release` alias).
- `projectType := ProjectType.ScalaLibrary` on published modules (core, lang,
  importer, library); example/root stay `NonPublished`. Root aggregates all modules
  and enables `KubuszokRootPlugin`; CI/test aliases come from `al.commandAliases(...)`.
- Cross-platform: `core`/`lang`/`library` build for JVM + Scala.js + Scala Native
  (`platforms` in build.sbt; they are pure Scala, no JVM-only APIs). `importer` stays
  JVM-only (needs `scala3-compiler` + `java.nio`), and so does `example`, whose tests
  drive the importer. Run all axes with `sbt test`, or per axis: `ci-jvm-3`,
  `ci-js-3`, `ci-native-3`.
- Formatting: scalafmt (`.scalafmt.conf`, dialect scala3, braceless DSL preserved via
  `rewrite.scala3.removeOptionalBraces = false`). CI checks it; locally run
  `scalafmtAll` and `scalafmtSbt` before committing. `scalafmtOnCompile` is on locally.
- Verify before pushing: `sbt "show version ; show isSnapshot"`, `sbt projects`,
  `sbt ci-jvm-3`, `sbt publishLocal`, `sbt "show coreJVM3/publish/skip"` (project ids
  get axis suffixes on sbt 2).

## Agent plugins

`.claude/settings.json` enables the `sbt`, `metals` and `sbt-kubuszok` plugins from
the `kubuszok` marketplace (kubuszok/agent-skills): use the sbt server (never bare
batch `sbt` in agents), Metals MCP for lookups/compile errors, and the sbt-kubuszok
skills when touching `project/plugins.sbt` or `build.sbt`.
