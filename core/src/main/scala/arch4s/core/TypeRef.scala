package arch4s.core

/** A lightweight reference to a class, trait or object by its fully qualified name. */
final case class TypeRef(fullName: String):
  def simpleName: String =
    val idx = fullName.lastIndexOf('.')
    if idx < 0 then fullName else fullName.substring(idx + 1)

  /** Best-effort package derived from the name; [[ScalaType]] carries the exact package. */
  def packageName: String =
    val idx = fullName.lastIndexOf('.')
    if idx < 0 then "" else fullName.substring(0, idx)

  def describe: String = fullName
end TypeRef
