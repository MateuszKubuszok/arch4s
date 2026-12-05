package arch4s.macros

import arch4s.core.{ClassName, MethodName, Package}

import scala.quoted.*

/** Compile-time validated name literals for the arch4s DSL:
  *
  * {{{
  * val web: Package     = pkg"com.myapp..web"          // '..' wildcard allowed
  * val foo: ClassName   = className"com.myapp.Foo"
  * val m:   MethodName  = methodName"com.myapp.Foo.bar"
  * }}}
  *
  * A malformed literal (bad segment, `...`, interpolation arguments, ...) is a **compile error**, not a runtime
  * surprise. Note: `package"..."` / `class"..."` are not possible - `package` and `class` are Scala keywords and cannot
  * be interpolator names - hence `pkg"..."`/`className"..."`.
  *
  * Implemented with Hearth (see `NameMacros`); the validation rules live in `arch4s.core.NameValidation` and are shared
  * with the runtime smart constructors.
  */
extension (sc: StringContext)
  inline def pkg(args: Any*): Package = ${ NameMacros.pkgImpl('sc, 'args) }
  inline def className(args: Any*): ClassName = ${ NameMacros.classNameImpl('sc, 'args) }
  inline def methodName(args: Any*): MethodName = ${ NameMacros.methodNameImpl('sc, 'args) }
