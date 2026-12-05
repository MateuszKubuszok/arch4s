package arch4s.core

import scala.reflect.ClassTag

/** Validation rules for name literals, shared by the runtime smart constructors below and by the compile-time
  * interpolators in `arch4s-macros` (`pkg"..."`, `className"..."`, `methodName"..."`), so both reject exactly the same
  * malformed names.
  */
object NameValidation:

  def isValidIdentifier(s: String): Boolean =
    s.nonEmpty &&
      Character.isJavaIdentifierStart(s.charAt(0)) &&
      s.substring(1).forall(Character.isJavaIdentifierPart)

  /** A package pattern: dot-separated identifiers where `..` is a wildcard matching any number of package segments
    * (ArchUnit syntax, see [[PackagePattern]]). Consecutive wildcards (`....`) are rejected as almost certainly a typo.
    */
  def validatePackagePattern(raw: String): Either[String, String] =
    if raw.isEmpty then Left("must not be empty")
    else if raw.contains("...") then Left("'...' is not valid - use '..' for a wildcard")
    else
      val tokens = raw.split("\\.", -1).toList
      val invalid = tokens.filter(t => t.nonEmpty && !isValidIdentifier(t))
      if invalid.nonEmpty then
        Left(s"invalid segment(s) ${invalid.map(t => s"'$t'").mkString(", ")}: expected a valid identifier or '..'")
      else Right(raw)

  /** A fully qualified (or simple) class name: dot-separated identifiers, no wildcards. */
  def validateClassName(raw: String): Either[String, String] =
    if raw.isEmpty then Left("must not be empty")
    else
      val tokens = raw.split("\\.", -1).toList
      val invalid = tokens.filter(t => !isValidIdentifier(t))
      if invalid.nonEmpty then
        Left(s"invalid segment(s) ${invalid.map(t => s"'$t'").mkString(", ")}: expected dot-separated identifiers")
      else Right(raw)

  /** A method name: a simple name or a dotted `Owner.method` name. */
  def validateMethodName(raw: String): Either[String, String] = validateClassName(raw)
end NameValidation

/** A validated package pattern (e.g. `com.example..web`). Prefer the `pkg"..."` interpolator from `arch4s-macros`,
  * which validates at compile time; `Package.apply` validates at runtime.
  */
opaque type Package = String

object Package:
  extension (p: Package) def value: String = p

  def fromString(raw: String): Either[String, Package] =
    NameValidation.validatePackagePattern(raw).map(_ => raw)

  def apply(raw: String): Package =
    fromString(raw).fold(e => throw IllegalArgumentException(s"invalid package pattern '$raw': $e"), identity)

  /** Internal: used by the `pkg"..."` macro after compile-time validation. Prefer the interpolator. */
  def fromValidated(raw: String): Package = raw
end Package

/** A validated class name (fully qualified or simple). Prefer `className"..."` (compile-time) or
  * `ClassName.fromClassTag[Foo]` (from a `ClassTag`); `ClassName.apply` validates at runtime.
  */
opaque type ClassName = String

object ClassName:
  extension (c: ClassName)
    def value: String = c

    /** Compares against a raw full name coming from the model (e.g. `ClassRef.fullName`). */
    def matchesFullName(fullName: String): Boolean = c.value == fullName

  def fromString(raw: String): Either[String, ClassName] =
    NameValidation.validateClassName(raw).map(_ => raw)

  def apply(raw: String): ClassName =
    fromString(raw).fold(e => throw IllegalArgumentException(s"invalid class name '$raw': $e"), identity)

  /** Internal: used by the `className"..."` macro after compile-time validation. */
  def fromValidated(raw: String): ClassName = raw

  /** From a `ClassTag` - the Scala replacement for Java's `Foo.class`: `ClassName.fromClassTag[Foo]`. The binary name
    * is translated to a TASTy-style full name: a trailing `$` (module class) is stripped and remaining `$` (nested
    * classes) become `.`.
    */
  def fromClassTag[T](using ct: ClassTag[T]): ClassName =
    val binary = ct.runtimeClass.getName
    val noModuleSuffix = if binary.endsWith("$") then binary.dropRight(1) else binary
    fromValidated(noModuleSuffix.replace('$', '.'))
end ClassName

/** A validated method name (`bar` or `com.example.Foo.bar`). Prefer `methodName"..."`. */
opaque type MethodName = String

object MethodName:
  extension (m: MethodName) def value: String = m

  def fromString(raw: String): Either[String, MethodName] =
    NameValidation.validateMethodName(raw).map(_ => raw)

  def apply(raw: String): MethodName =
    fromString(raw).fold(e => throw IllegalArgumentException(s"invalid method name '$raw': $e"), identity)

  /** Internal: used by the `methodName"..."` macro after compile-time validation. */
  def fromValidated(raw: String): MethodName = raw
end MethodName
