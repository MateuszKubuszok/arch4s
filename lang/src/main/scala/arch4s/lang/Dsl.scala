package arch4s.lang

import arch4s.core.{ClassName, MemberKind, Package, ScalaClass}

import scala.annotation.targetName
import scala.collection.mutable
import scala.reflect.ClassTag

/** Entry points of the rule DSL. Usage (braceless or with braces):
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
  * below are top-level defs whose `using RuleScope` parameter is filled by that context function, which makes them
  * callable bare inside the block.
  *
  * Additional entry points: `noClasses.should:` (inverted - `access` becomes a prohibition),
  * `theClass("com.x.Foo").should:` (rule about one class), and `priority(Priority.HIGH).classes.should:`.
  */
val classes: ClassesRoot = new ClassesRoot

/** Inverted entry point: `noClasses.should: inPackage(p): access(q)` means "no class in p may access q" (ArchUnit's
  * `noClasses()`).
  */
val noClasses: ClassesRoot = new ClassesRoot(invert = true)

/** Entry point for a rule about a single class: `theClass("com.x.Foo").should: ...`. */
def theClass(fullName: String): ClassesRoot = new ClassesRoot(className = Some(fullName))

/** Entry point for a rule about a single class via `ClassTag` - the Scala replacement for Java's `Foo.class`:
  * `theClass[com.x.Foo].should: ...`.
  */
def theClass[T](using ct: ClassTag[T]): ClassesRoot = theClass(ClassName.fromClassTag[T].value)

/** Selector for a single class via `ClassTag`: `access(aClass[com.x.Foo])` or `classes in aClass[com.x.Foo]`.
  */
def aClass[T](using ct: ClassTag[T]): ClassSelector = ClassSelector.aClass[T]

/** Entry point to set the rule priority: `priority(Priority.HIGH).classes.should: ...`. */
def priority(p: Priority): PriorityRoot = new PriorityRoot(p)

final class PriorityRoot(p: Priority):
  def classes: ClassesRoot = new ClassesRoot(priority = p)
  def noClasses: ClassesRoot = new ClassesRoot(invert = true, priority = p)
  def theClass(name: String): ClassesRoot = new ClassesRoot(className = Some(name), priority = p)
end PriorityRoot

final class ClassesRoot(
    invert: Boolean = false,
    className: Option[String] = None,
    priority: Priority = Priority.MEDIUM
):
  infix def inPackage(pattern: String): ClassSelector =
    ClassSelector.all.inPackage(pattern)

  /** `classes in pkg"com.myapp..web"` - compile-time validated package pattern (arch4s-macros). Overloads share
    * erasure, disambiguated with `@targetName`.
    */
  @targetName("inPkg")
  infix def in(p: Package): ClassSelector = ClassSelector.all.in(p)

  /** `classes in className"com.myapp.Foo"` - exact class by name. */
  @targetName("inClassName")
  infix def in(c: ClassName): ClassSelector = ClassSelector.all.in(c)

  def that(p: ScalaClass => Boolean, predicateDescription: String): ClassSelector =
    ClassSelector.all.that(p, predicateDescription)

  def should(body: RuleScope ?=> Unit): ArchRule = RuleBuilder.build(body, invert, className, priority)
end ClassesRoot

// ---- DSL verbs, callable bare inside a `should` block (their `using RuleScope` is
// ---- filled by the block's context function) ----

def inPackage(pattern: String)(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.inPackageSegment(pattern)(body)

def inClass(fullName: String)(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.inClassSegment(fullName)(body)

/** Segment verb with a compile-time validated pattern: `in pkg"com.myapp..web": ...`. Overloads share erasure,
  * disambiguated with `@targetName`.
  */
@targetName("inPkg")
def in(p: Package)(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.inPackageSegment(p.value)(body)

/** Segment verb for one exact class: `in className"com.myapp.Foo": ...`. */
@targetName("inClassName")
def in(c: ClassName)(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.inClassSegment(c.value)(body)

def access(target: ClassSelector)(using s: RuleScope): Unit =
  s.registerAccess(Directive(target, s.currentOriginKinds))

def not(body: => Unit)(using s: RuleScope): Unit =
  s.negate(body)

def onlyBeAccessedBy(targets: ClassSelector*)(using s: RuleScope): Unit =
  s.registerOnlyBeAccessedBy(targets.toList)

/** Restricts access directives inside the block to dependencies originating from methods. */
def methods(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.withOriginKinds(Set(MemberKind.Method, MemberKind.Extension))(body)

/** Restricts access directives inside the block to dependencies originating from fields. */
def fields(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.withOriginKinds(Set(MemberKind.Val, MemberKind.Var))(body)

/** Restricts access directives inside the block to dependencies originating from any member. */
def members(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.withOriginKinds(
    Set(MemberKind.Constructor, MemberKind.Method, MemberKind.Extension, MemberKind.Val, MemberKind.Var)
  )(body)

/** Restricts access directives inside the block to dependencies originating from code units (methods, extensions,
  * constructors).
  */
def codeUnits(body: RuleScope ?=> Unit)(using s: RuleScope): Unit =
  s.withOriginKinds(Set(MemberKind.Constructor, MemberKind.Method, MemberKind.Extension))(body)

/** The context available inside a `should` block (provided as the context function's given). Users normally do not
  * touch this directly; they use the DSL verbs above.
  */
trait RuleScope:
  def classesRoot: ClassesRoot
  def currentOriginKinds: Set[MemberKind]
  def inPackageSegment(pattern: String)(body: RuleScope ?=> Unit): Unit
  def inClassSegment(fullName: String)(body: RuleScope ?=> Unit): Unit
  def registerAccess(d: Directive): Unit
  def registerOnlyBeAccessedBy(targets: List[ClassSelector]): Unit
  def negate(body: => Unit): Unit
  def withOriginKinds(kinds: Set[MemberKind])(body: RuleScope ?=> Unit): Unit
end RuleScope

private object RuleBuilder:
  def build(body: RuleScope ?=> Unit, invert: Boolean, rootClassName: Option[String], priority: Priority): ArchRule =
    val builder = new Builder(invert, rootClassName, priority)
    body(using builder.scope)
    builder.toRule()

final private class SegmentBuilder(val pattern: Option[String], val className: Option[String]):
  val permissions = mutable.ListBuffer[Directive]()
  val prohibitions = mutable.ListBuffer[Directive]()
  val onlyBeAccessedBy = mutable.ListBuffer[ClassSelector]()
  var negating = false
  var checkReverse = false
  def hasDirectives: Boolean = permissions.nonEmpty || prohibitions.nonEmpty || checkReverse
  def toSpec: SegmentSpec =
    SegmentSpec(
      pattern,
      className,
      permissions.toList,
      prohibitions.toList,
      onlyBeAccessedBy.toList,
      checkReverse,
      mayOnly = permissions.nonEmpty
    )

final private class Builder(invert: Boolean, rootClassName: Option[String], priority: Priority):
  private val root = SegmentBuilder(None, rootClassName)
  private val stack = mutable.Stack[SegmentBuilder](root)
  private val originStack = mutable.Stack[Set[MemberKind]](Set.empty)
  private val segments = mutable.ListBuffer[SegmentBuilder]()

  val scope: RuleScope = new RuleScope:
    def classesRoot: ClassesRoot = arch4s.lang.classes
    def currentOriginKinds: Set[MemberKind] = originStack.top

    private def pushSegment(seg: SegmentBuilder)(body: RuleScope ?=> Unit): Unit =
      segments += seg
      stack.push(seg)
      try body(using this)
      finally { val _ = stack.pop() }

    def inPackageSegment(pattern: String)(body: RuleScope ?=> Unit): Unit =
      pushSegment(SegmentBuilder(Some(pattern), None))(body)

    def inClassSegment(fullName: String)(body: RuleScope ?=> Unit): Unit =
      pushSegment(SegmentBuilder(None, Some(fullName)))(body)

    def registerAccess(d: Directive): Unit =
      val seg = stack.top
      val prohibit = seg.negating != invert
      if prohibit then seg.prohibitions += d
      else seg.permissions += d

    def registerOnlyBeAccessedBy(targets: List[ClassSelector]): Unit =
      stack.top.onlyBeAccessedBy ++= targets
      stack.top.checkReverse = true

    def negate(body: => Unit): Unit =
      val seg = stack.top
      seg.negating = true
      try body
      finally seg.negating = false

    def withOriginKinds(kinds: Set[MemberKind])(body: RuleScope ?=> Unit): Unit =
      originStack.push(kinds)
      try body(using this)
      finally { val _ = originStack.pop() }

  def toRule(): ArchRule =
    val all =
      (if root.hasDirectives then List(root) else Nil) ++ segments.toList
    val desc = if invert then "no classes should" else "classes should"
    Rules.segments(desc, all.map(_.toSpec), priority)
end Builder
