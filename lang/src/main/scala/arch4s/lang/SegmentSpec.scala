package arch4s.lang

import arch4s.core.PackagePattern

/** One segment of a rule: applies to classes in `pattern`, with allowed (`permissions`) and forbidden (`prohibitions`)
  * dependency targets.
  *
  * Semantics per segment, for every class C in the segment and every dependency of C to a target T inside the imported
  * model:
  *   - if T matches a prohibition, that is a violation;
  *   - else, if the segment has at least one permission, T must either live in the segment's own package or match a
  *     permission ("may only access"), otherwise violation.
  */
final case class SegmentSpec(
    pattern: Option[String],
    permissions: List[ClassSelector] = Nil,
    prohibitions: List[ClassSelector] = Nil,
    /** When true, dependencies to classes outside the segment's own package must match a permission ("may only
      * access"), even if `permissions` is empty.
      */
    mayOnly: Boolean = false
):
  def description: String =
    pattern.fold("all classes")(p => s"classes in package '$p'")

  def matchesPackage(pkg: String): Boolean =
    pattern.forall(PackagePattern.matches(_, pkg))
end SegmentSpec
