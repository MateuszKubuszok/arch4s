package arch4s.lang

import arch4s.core.ScalaClass

import scala.collection.mutable

/** Entry point of the rule DSL. Usage (braceless or with braces):
  * {{{
  * import arch4s.lang.*
  *
  * val rule = classes.should:
  *   inPackage("com.myapp..web"):
  *     not(access(classes inPackage "com.myapp..infra"))
  *     access(classes inPackage "com.myapp..service")
  * }}}
  *
  * The body of `should` is a context function (`RuleScope ?=> Unit`), so no `_.` lambdas are needed: the DSL verbs
  * [[inPackage]], [[access]] and [[not]] are top-level defs whose `using RuleScope` parameter is filled by that context
  * function, which makes them callable bare inside the block.
  */
val classes: ClassesRoot = new ClassesRoot

final class ClassesRoot:
  infix def inPackage(pattern: String): ClassSelector =
    ClassSelector.all.inPackage(pattern)

  def that(p: ScalaClass => Boolean, predicateDescription: String): ClassSelector =
    ClassSelector.all.that(p, predicateDescription)

  def should(body: RuleScope ?=> Unit): ArchRule = RuleBuilder.build(body)
end ClassesRoot

def inPackage(pattern: String)(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.inPackageSegment(pattern)(body)

def access(target: ClassSelector)(using s: RuleScope): Unit =
  s.registerAccess(target)

def not(body: => Unit)(using s: RuleScope): Unit =
  s.negate(body)

/** The context available inside a `should` block (provided as the context function's given). Users normally do not
  * touch this directly; they use the DSL verbs above.
  */
trait RuleScope:
  def classesRoot: ClassesRoot
  def inPackageSegment(pattern: String)(body: RuleScope ?=> Unit): Unit
  def registerAccess(target: ClassSelector): Unit
  def negate(body: => Unit): Unit
end RuleScope

private object RuleBuilder:
  def build(body: RuleScope ?=> Unit): ArchRule =
    val builder = new Builder
    body(using builder.scope)
    builder.toRule()

final private class SegmentBuilder(val pattern: Option[String]):
  val permissions = mutable.ListBuffer[ClassSelector]()
  val prohibitions = mutable.ListBuffer[ClassSelector]()
  var negating = false
  def hasDirectives: Boolean = permissions.nonEmpty || prohibitions.nonEmpty
  def toSpec: SegmentSpec =
    SegmentSpec(pattern, permissions.toList, prohibitions.toList, mayOnly = permissions.nonEmpty)

final private class Builder:
  private val root = SegmentBuilder(None)
  private val stack = mutable.Stack[SegmentBuilder](root)
  private val segments = mutable.ListBuffer[SegmentBuilder]()

  val scope: RuleScope = new RuleScope:
    def classesRoot: ClassesRoot = arch4s.lang.classes

    def inPackageSegment(pattern: String)(body: RuleScope ?=> Unit): Unit =
      val seg = SegmentBuilder(Some(pattern))
      segments += seg
      stack.push(seg)
      try body(using this)
      finally { val _ = stack.pop() }

    def registerAccess(target: ClassSelector): Unit =
      val seg = stack.top
      if seg.negating then seg.prohibitions += target
      else seg.permissions += target

    def negate(body: => Unit): Unit =
      val seg = stack.top
      seg.negating = true
      try body
      finally seg.negating = false

  def toRule(): ArchRule =
    val all =
      (if root.hasDirectives then List(root) else Nil) ++ segments.toList
    Rules.segments("classes should", all.map(_.toSpec))
end Builder
