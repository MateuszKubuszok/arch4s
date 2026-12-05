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
  "com.kubuszok" %% "arch4s-lang" % "0.1.0",     // DSL + compile-time validated name literals (pkg"..." etc.)
  "com.kubuszok" %% "arch4s-library" % "0.1.0",
  "com.kubuszok" %% "arch4s-importer" % "0.1.0" % Test // JVM only: needs scala3-compiler at runtime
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
  val imported = TastyImporter.importSystemProperty().inPackage(pkg"com.myapp..")

  test("web layer does not access infra directly") {
    val rule = classes.should:
      in(pkg"com.myapp..web"):
        not(access(classes in pkg"com.myapp..infra"))
        access(classes in pkg"com.myapp..service")
    rule.check(imported)
  }

  test("no package dependency cycles") {
    Slices.noPackageCycles().check(imported)
  }
```

`rule.check(imported)` throws an `Arch4sAssertionError` listing every violation with the origin member and
`file:line`; the non-throwing `rule.checkEither(imported)` returns `Either[NonEmptyViolations, Unit]` instead.
E.g.:

```
Architecture rule violated: classes should
  classes in package 'com.myapp..web':
    not access classes in package 'com.myapp..infra'
  - com.myapp.web.WebController.run calls com.myapp.infra.db.UserRepository (.../WebController.scala:8)
```

## The DSL

`classes.should:` takes a **context function**, so the block reads braceless without `_.` lambdas; the verbs
`in`, `access`, `not` are resolved through its `using RuleScope` parameter:

```scala
val rule = classes.should:
  in(pkg"com.myapp..web"):                       // segment: classes in this package
    not(access(classes in pkg"com.myapp..infra"))  // prohibition
    access(classes in pkg"com.myapp..service")     // permission ("may only access")
```

Semantics per segment: a dependency to a prohibited target is a violation (prohibitions also match classes
outside the imported model, so "no `java.util.logging`" works); if a segment has permissions, dependencies to
imported classes outside the segment's own package must match one of them. Rules compose with `.and`/`.or`;
a rule is a plain function `ScalaClasses => EvaluationResult` (`ArchRule(description, evaluate)`), so
`rule.evaluate.andThen(...)` and `rule(classes)` work too.

### Compile-time validated names: `pkg"..."`, `theClass"..."`, `typeName"..."`, `method"..."`

Selectors and segments take **opaque, validated name types** instead of raw strings. The interpolators in
`arch4s.lang` (implemented with [Hearth](https://github.com/kubuszok/hearth), cross-published for JVM/JS/Native)
check the literal at **compile time** — a malformed name is a compile error, not a rule that silently matches
nothing at runtime:

```scala
classes in pkg"com.myapp..web"              // Package: '..' wildcard allowed
classes in theClass"com.myapp.web.Foo"      // same as theClass[com.myapp.web.Foo] - a ClassRoot
classes in typeName"com.myapp.web.Foo"      // TypeName: exact type (generic args allowed)
classes in typeName"scala.List[scala.Int]"  // -> the erased class scala.collection.immutable.List in the model
method"com.myapp.web.Foo.run"               // MethodName
```

(`package"..."`/`class"..."` are not possible — `package` and `class` are Scala keywords and cannot be
interpolator names.) Outside macro-enabled code, `Package("...")`/`TypeName("...")` construct the same
validated values at runtime.

A single `import arch4s.lang.*` is the whole DSL, on every platform: `theClass[Foo]` (macro) and
`theClass"..."` (literal) — and likewise `method(...)` / `method"..."` — coexist as overloads declared in the
same `dsl` object. Validation failures are structured: `fromString` returns
`Either[ValidationErrors, _]` where `ValidationErrors` is a non-empty `SortedSet` of the `NameError` enum
(`Empty`, `TripleDot`, `InvalidSegment(segment)`, `WildcardNotAllowed`) - match on structure, not on message strings.

**Why the double dots?** `..` is ArchUnit's wildcard: `com.myapp..web` matches `com.myapp.web` and any deeper
package ending in `web` (`com.myapp.app.web`, ...) — zero or more segments in between. `pkg"com.myapp..web"`
accepts `..` explicitly and rejects malformed patterns like `com.myapp...web`.

### No `Foo.class` — one name: `theClass`

Where Java ArchUnit passes `WebController.class`, use `theClass` — a macro, so no `ClassTag` is needed.
`theClass[Foo]` computes the model name at **compile time** from the type itself: primitives map to
`scala.Int` etc., arrays to `scala.Array`, objects to their module name, and opaque types keep their own
name (a `ClassTag` would erase `opaque type UserId = String` to `java.lang.String`). If the type contains
a bare abstract type parameter — e.g. `theClass[A]` inside a generic method or a `foreach`-built rule
collection (`theClass[Foo[A]]` still erases statically to `Foo`) — the name is resolved at **runtime** from
Hearth's runtime-aware `hearth.typename.TypeName[T]`, derived at the call site: add
`using hearth.typename.TypeName[T]` to the enclosing method. Unlike `ClassTag`, this also prints opaque types
correctly (`theClass[A]` with `A = UserId` yields `...UserId`, not the erased underlying class). The literal spelling `theClass"com.myapp.Foo"` is validated at compile
time. Both produce a `ClassRoot`, usable as a rule root, as a selector, and — via `scala.Dynamic` — for
member selection:

```scala
theClass[com.myapp.web.WebController].should: ...        // rule about one class
theClass"com.myapp.web.WebController".should: ...        // same, by validated name
access(theClass[com.myapp.infra.db.UserRepository])      // selector for one class
classes in theClass[com.myapp.web.WebController]         // selector inside `classes in ...`
method(theClass[WebController].handle):                  // only dependencies from that member
  not(access(classes in pkg"com.myapp..infra"))
```

`theClass[Foo].handle` yields a validated `MethodName` (`com.myapp.web.WebController.handle`) — the member name
is not checked against the imported model at compile time (that would require reading TASTy in the macro), so a
typo simply matches no dependencies at check time.

Primitives, arrays and objects are translated to their model names: `theClass[Int]` -> `scala.Int`,
`theClass[Array[String]]` -> `scala.Array`, `theClass[Foo.type]` -> `com.example.Foo`. Opaque types keep their
own name (`theClass[UserId]` -> `com.example.UserId`, since the macro sees the opaque alias where `ClassTag`
would erase it to the underlying class); the importer records opaque types as their own dependency targets,
not dealiased.

### More entry points and verbs

```scala
noClasses.should:                       // inverted: `access` becomes a prohibition
  in(pkg"com.myapp..web"):
    access(classes in pkg"com.myapp..infra")

theClass[com.myapp.web.WebController].should:   // rule about a single class (macro)
  not(access(classes in pkg"com.myapp..infra"))

priority(Priority.HIGH).classes.should: ...       // priorities order violations in reports

classes.should:
  in(pkg"com.myapp..domain"):
    onlyBeAccessedBy(classes in pkg"com.myapp..service")  // reverse-dependency rule

classes.should:
  in(pkg"com.myapp..web"):
    methods:                                // or fields / members / codeUnits
      not(access(classes in pkg"com.myapp..infra"))
```

Selectors also support `that(predicate, description)`, `and`, `or`, `annotatedWith`, `haveNameMatching`,
`withFlag` — e.g. `classes that (_.isCaseClass, "are case classes")`.

`rule.allowEmptyShould` permits a rule that matched zero classes (ArchUnit's `AllowEmptyShould`);
`rule.asPriority(p)` / `rule.as("description")` adjust an existing rule.

### Named rules and rule sets

Give a rule a short name with `rule.named("...")`, then aggregate rules into an `ArchRuleSet` - one import,
one pass over the model, and the report says *which* rules were violated:

```scala
val suite = ArchRuleSet(
  "app rules",
  noInfraFromWeb.named("no infra from web"),
  Slices.noPackageCycles().named("acyclic"))

suite.checkAll(imported)        // throws, listing each violated rule by name with its violations
suite.checkAllEither(imported)  // Either[RuleFailures, Unit] - structured: failures.ruleNames
```

### `@publicApi` / `@internal`

`arch4s.core.publicApi` / `arch4s.core.internal` annotations (captured by the importer on classes and members)
are checked by `arch4s.library.PublicApi` rules: `noPublicApiDependsOnInternal` (public API must not depend on
internal code) and `internalOnlyAccessedBy(pkg"...")` (internal classes only accessed from allowed packages).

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
- `PublicApi.noPublicApiDependsOnInternal` / `PublicApi.internalOnlyAccessedBy(pkg"...")` - `@publicApi`/
  `@internal` checks (annotations from `arch4s.core`).

## Modules

| Module | Contents | Platforms |
|---|---|---|
| `arch4s-core` | backend-agnostic model: `ScalaClasses`, `ScalaClass`, `Member`, `Dependency`, `PackagePattern`, opaque name types (`Package`, `TypeName`, `MethodName`) + structured `NameError` validation | JVM, JS, Native |
| `arch4s-lang` | `ArchRule`, `EvaluationResult`, `Violation`, the DSL incl. compile-time validated interpolators `pkg"..."`/`theClass"..."`/`typeName"..."`/`method"..."` and the `theClass[T]` macro (Hearth-based) | JVM, JS, Native |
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
- **Lang**: `classes`/`noClasses`/`theClass`, `in(pkg"...")` segments (compile-time validated in `arch4s.lang`
  itself), `access`/`not` (permissions and
  prohibitions), `onlyBeAccessedBy` (reverse dependencies), member-level verbs (`methods`, `fields`,
  `members`, `codeUnits`), selector predicates (`that`, `annotatedWith`, `haveNameMatching`, `withFlag`),
  single-class selection via the `theClass[T]` macro (root and selector, instead of Java's `Foo.class`),
  rule composition (`and`/`or`/`as`), `priority`, `allowEmptyShould`, optional rule names (`named`) and
  aggregated verification via `ArchRuleSet.checkAll`/`checkAllEither` (per-rule failure report), plus
  `checkEither` for non-throwing single-rule checks.
- **Library**: layered/onion/hexagonal architectures, package and class cycle detection, freezing rules
  (`ViolationStore`, `TextFileViolationStore` on JVM), PlantUML dependency diagrams, Lakos metrics,
  modules-by-annotation, general coding rules, `@publicApi`/`@internal` checks (`PublicApi`).

## License

Apache-2.0, see [LICENSE](LICENSE).
