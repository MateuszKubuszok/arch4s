# arch4s

Architecture testing for Scala 3, inspired by [ArchUnit](https://github.com/TNG/ArchUnit) — but instead of
scanning JVM bytecode with ASM, it reads **TASTy files** with a
[`TastyInspector`](https://docs.scala-lang.org/scala3/reference/metaprogramming/tasty-inspect.html).

That one change buys two things:

- **Cross-platform.** TASTy is emitted by every Scala 3 backend — JVM, Scala.js and Scala Native — so the
  same inspection works on code compiled for any of them. (The inspector itself runs on the JVM, inside your
  tests; the library modules `core`/`lang`/`library` are themselves cross-compiled to all three platforms.)
- **Better type awareness.** TASTy contains the full *typed* tree: exact generic types, annotations, sealed
  hierarchies, extension methods, givens, source positions — not erased bytecode. Dependencies are extracted as
  typed edges (inheritance, type references, calls, field accesses, instantiations, annotations) attributed to
  the enclosing member, with `file:line` for readable violation reports.

## Quick start

Add the modules to your test dependencies (Scala 3.9.0, published for JVM/Scala.js/Scala Native):

```scala
libraryDependencies ++= Seq(
  "com.kubuszok" %% "arch4s-lang" % "0.1.0",
  "com.kubuszok" %% "arch4s-library" % "0.1.0",
  "com.kubuszok" %% "arch4s-importer" % "0.1.0" % Test
)

// hand the compiled .tasty files to the forked test JVM
Test / fork := true
Test / javaOptions += s"-Darch4s.tastyClasspath=${(Compile / classDirectory).value}"
```

Then write a plain test — no runner or annotations needed:

```scala
import arch4s.importer.TastyImporter
import arch4s.lang.*
import arch4s.library.*

class ArchitectureTest extends munit.FunSuite:
  val imported = TastyImporter.importSystemProperty().inPackage("com.myapp..")

  test("web layer does not access infra directly") {
    val rule = classes.should:
      inPackage("com.myapp..web"):
        not(access(classes inPackage "com.myapp..infra"))
        access(classes inPackage "com.myapp..service")
    rule.check(imported)
  }

  test("no package dependency cycles") {
    Slices.noPackageCycles().check(imported)
  }
```

`rule.check(imported)` throws an `Arch4sAssertionError` listing every violation with the origin member and
`file:line`, e.g.:

```
Architecture rule violated: classes should
  classes in package 'com.myapp..web':
    not access classes in package 'com.myapp..infra'
  - com.myapp.web.WebController.run calls com.myapp.infra.db.UserRepository (.../WebController.scala:8)
```

## The DSL

`classes.should:` takes a **context function**, so the block reads braceless without `_.` lambdas; the verbs
`inPackage`, `access`, `not` are resolved through its `using RuleScope` parameter:

```scala
val rule = classes.should:
  inPackage("com.myapp..web"):        // segment: classes in this package
    not(access(classes inPackage "com.myapp..infra"))   // prohibition
    access(classes inPackage "com.myapp..service")      // permission ("may only access")
```

Semantics per segment: a dependency to a prohibited target is a violation (prohibitions also match classes
outside the imported model, so "no `java.util.logging`" works); if a segment has permissions, dependencies to
imported classes outside the segment's own package must match one of them. Rules compose with `.and`/`.or`;
a rule is a plain function `ScalaClasses => EvaluationResult` (`ArchRule(description, evaluate)`), so
`rule.evaluate.andThen(...)` and `rule(classes)` work too.

Selectors support `inPackage`, `that(predicate, description)`, `and`, `or`, `annotatedWith`,
`haveNameMatching`, `withFlag` — e.g. `classes that (_.isCaseClass, "are case classes")`.

More entry points and verbs:

```scala
noClasses.should:                       // inverted: `access` becomes a prohibition
  inPackage("com.myapp..web"):
    access(classes inPackage "com.myapp..infra")

theClass("com.myapp.web.WebController").should:   // rule about a single class
  not(access(classes inPackage "com.myapp..infra"))

priority(Priority.HIGH).classes.should: ...       // priorities order violations in reports

classes.should:
  inPackage("com.myapp..domain"):
    onlyBeAccessedBy(classes inPackage "com.myapp..service")  // reverse-dependency rule

classes.should:
  inPackage("com.myapp..web"):
    methods:                                // or fields / members / codeUnits
      not(access(classes inPackage "com.myapp..infra"))
```

`rule.allowEmptyShould` permits a rule that matched zero classes (ArchUnit's `AllowEmptyShould`);
`rule.asPriority(p)` / `rule.as("description")` adjust an existing rule.

## Library rules

- `Architectures.layeredArchitecture(Layer("web", "com.myapp..web"), ...)` — each layer may only depend on
  layers below it; `Architectures.onionArchitecture(domain, application, adapters)` and
  `Architectures.hexagonalArchitecture(domain, ports, adapters)` are ready-made styles.
- `Slices.noPackageCycles(pattern)` / `Slices.noClassCycles(packagePattern)` — Tarjan SCC over the
  package/class dependency graph; reports one concrete cycle per cyclic group (`a -> b -> c -> a`).
- `Freeze.freeze(rule, store)` — ArchUnit's freezing rule: violations already in a `ViolationStore`
  (e.g. `TextFileViolationStore` on the JVM) are tolerated, only new ones fail. `Freeze.writeStore`
  re-generates the store.
- `PlantUml.checkDependencies(diagram)` — every package dependency in the model must be allowed by an
  `A --> B` line in the diagram.
- `Metrics.lakos(model)` — class/edge counts, SCC count and cyclic-edge count.
- `Modules.noCyclicModuleDependencies(annotation)` — modules defined by a marker annotation must not
  form cycles (`Modules.modulesByAnnotation` rolls classes up to modules).
- `GeneralCodingRules.noJavaUtilLogging` / `noJodaTime` / `noGenericExceptions`.

## Modules

| Module | Contents | Platforms |
|---|---|---|
| `arch4s-core` | backend-agnostic model: `ScalaClasses`, `ScalaClass`, `Member`, `Dependency`, `PackagePattern` | JVM, JS, Native |
| `arch4s-lang` | `ArchRule`, `EvaluationResult`, `Violation`, the DSL | JVM, JS, Native |
| `arch4s-library` | `Architectures`, `Slices`, `Freeze`, `PlantUml`, `Metrics`, `Modules`, `GeneralCodingRules` | JVM, JS, Native |
| `arch4s-importer` | `TastyImporter` (TASTy → model via `scala3-tasty-inspector`; needs `scala3-compiler` at runtime) | JVM only |
| `arch4s-example` | demo app + munit architecture tests over its own `.tasty` | JVM only |

Import entry points: `TastyImporter.importPaths(Seq(...), options)` (dirs, `.tasty` files, jars),
`importClasspath(cp, options)`, `importSystemProperty("arch4s.tastyClasspath")` (wired via
`Test / javaOptions`). `ImportOptions` filters what gets imported: `doNotIncludeJars`,
`doNotIncludeTests`, `excludePackages(...)`, `onlyPackages(...)`, custom path-segment excludes.
The inspector must run with the same Scala 3 version that produced the `.tasty` files — use
`% scalaVersion.value` in your build.

The model captures, per member: signatures, parameter/return types, flags, annotations, `@throws`
clauses, and source positions; dependency edges cover inheritance, type references, calls, field accesses,
instantiations, annotations and `isInstanceOf`/`asInstanceOf` checks, attributed to the enclosing member.

## Status vs ArchUnit

All ArchUnit capabilities are covered **except the JUnit-style runner** (`@ArchTest` + `ArchUnitRunner`),
which is intentionally replaced by plain test-framework usage (any framework — the examples use munit):
you call `TastyImporter` once and `rule.check(imported)` in ordinary tests.

Covered, mapping to ArchUnit's API:

- **Import**: `TastyImporter` with `ImportOptions` filters (jars/tests/packages/path segments) — instead of
  `ClassFileImporter` + `ImportOptions`, TASTy files are inspected.
- **Model**: classes with flags/annotations/parents, members with signatures and `@throws` clauses, and
  typed dependency edges (including `instanceof`) with `file:line` positions.
- **Lang**: `classes`/`noClasses`/`theClass`, `inPackage` segments, `access`/`not` (permissions and
  prohibitions), `onlyBeAccessedBy` (reverse dependencies), member-level verbs (`methods`, `fields`,
  `members`, `codeUnits`), selector predicates (`that`, `annotatedWith`, `haveNameMatching`, `withFlag`),
  rule composition (`and`/`or`/`as`), `priority`, `allowEmptyShould`.
- **Library**: layered/onion/hexagonal architectures, package and class cycle detection, freezing rules
  (`ViolationStore`, `TextFileViolationStore` on JVM), PlantUML dependency diagrams, Lakos metrics,
  modules-by-annotation, general coding rules.

## License

Apache-2.0, see [LICENSE](LICENSE).
