package arch4s.macros

import arch4s.core.{MethodName, Package, TypeName}

import scala.quoted.*

/** Re-export the whole rule DSL so that on the JVM a single `import arch4s.macros.*` is enough. The interpolators below
  * share names with DSL members (`theClass"..."` vs `theClass[Foo]`, `method"..."` vs `method(...)`) and, being in this
  * same file, form one overload group with the re-exported defs.
  */
export arch4s.lang.dsl.*
export arch4s.lang.{
  Arch4sAssertionError,
  ArchRule,
  ArchRuleSet,
  ClassSelector,
  Directive,
  EvaluationResult,
  NonEmptyViolations,
  Priority,
  RuleFailure,
  RuleFailures,
  Rules,
  SegmentSpec,
  Violation
}

/** Compile-time validated name literals for the arch4s DSL:
  *
  * {{{
  * val web:   Package    = pkg"com.myapp..web"         // '..' wildcard allowed
  * val foo:   TypeName   = typeName"com.myapp.Foo"     // generic args allowed: typeName"scala.List[scala.Int]"
  * val m:     MethodName = method"com.myapp.Foo.bar"
  * val cls:   ClassRoot  = theClass"com.myapp.Foo"     // same as theClass[Foo], validated at compile time
  * }}}
  *
  * `arch4s.macros` re-exports `arch4s.lang` (its `dsl` object plus the public types), so on the JVM a single
  * `import arch4s.macros.*` brings the whole DSL plus these interpolators; `theClass[Foo]` (ClassTag) and
  * `theClass"..."` then coexist as overloads. (Importing `arch4s.lang.*` and `arch4s.macros.*` together would make
  * those names ambiguous - use just `arch4s.macros.*`.) }}}
  *
  * A malformed literal (bad segment, `...`, wildcard in a type name, interpolation arguments, ...) is a **compile
  * error** listing every structured problem, not a runtime surprise. Note: `package"..."` / `class"..."` are not
  * possible - `package` and `class` are Scala keywords and cannot be interpolator names - hence
  * `pkg"..."`/`typeName"..."`.
  *
  * Implemented with Hearth (see `NameMacros`); the validation rules live in `arch4s.core.NameValidation` and are shared
  * with the runtime smart constructors.
  */
extension (sc: StringContext)
  inline def pkg(args: Any*): Package = ${ NameMacros.pkgImpl('sc, 'args) }
  inline def theClass(args: Any*): arch4s.lang.ClassRoot = ${ NameMacros.theClassImpl('sc, 'args) }
  inline def typeName(args: Any*): TypeName = ${ NameMacros.typeNameImpl('sc, 'args) }
  inline def method(args: Any*): MethodName = ${ NameMacros.methodImpl('sc, 'args) }
