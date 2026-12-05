package arch4s.macros

import arch4s.core.{MethodName, Package, TypeName}

import scala.quoted.*

/** Compile-time validated name literals for the arch4s DSL:
  *
  * {{{
  * val web: Package     = pkg"com.myapp..web"          // '..' wildcard allowed
  * val foo: TypeName    = typeName"com.myapp.Foo"        // generic args allowed: typeName"scala.List[scala.Int]"
  * val m:   MethodName  = methodName"com.myapp.Foo.bar"
  * }}}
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
  inline def typeName(args: Any*): TypeName = ${ NameMacros.typeNameImpl('sc, 'args) }
  inline def methodName(args: Any*): MethodName = ${ NameMacros.methodNameImpl('sc, 'args) }
