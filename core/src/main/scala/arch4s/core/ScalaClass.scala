package arch4s.core

/** An imported class, trait or object with its members and outgoing dependencies. */
final case class ScalaClass(
    ref: ClassRef,
    packageName: String,
    flags: Set[ClassFlag],
    annotations: List[ClassRef],
    parents: List[ClassRef],
    members: List[Member],
    dependencies: List[Dependency],
    pos: Option[SourcePos] = None
):
  def name: String = ref.fullName
  def simpleName: String = ref.simpleName

  def isTrait: Boolean = flags(ClassFlag.Trait)
  def isAbstract: Boolean = flags(ClassFlag.Abstract)
  def isFinal: Boolean = flags(ClassFlag.Final)
  def isCaseClass: Boolean = flags(ClassFlag.Case)
  def isSealed: Boolean = flags(ClassFlag.Sealed)
  def isEnum: Boolean = flags(ClassFlag.Enum)
  def isObject: Boolean = flags(ClassFlag.Object)

  def methods: List[Member] = members.filter(m => m.kind == MemberKind.Method || m.kind == MemberKind.Extension)
  def fields: List[Member] = members.filter(m => m.kind == MemberKind.Val || m.kind == MemberKind.Var)
end ScalaClass
