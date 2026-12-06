package arch4s.lang

import scala.quoted.*

/** Macro implementations behind the DSL interpolators (`pkg"..."`, `theType"..."`, `typeName"..."`, `method"..."`) and
  * `theType[T]`, all declared in `object dsl` (Dsl.scala). Built on Hearth's `MacroCommonsScala3` cake; the literal
  * validation rules live in `arch4s.core.NameValidation` and are shared with the runtime smart constructors.
  */
final private[arch4s] class DslMacros(q: Quotes) extends hearth.MacroCommonsScala3(using q):
  // use the native quoted Expr/Type (the Hearth cake's own Expr needs ExprCodec givens we don't need here)
  import scala.quoted.{Expr, Type}
  import quotes.reflect.*

  // ---- literal interpolators ----

  def pkgImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[arch4s.core.Package] =
    checked(sc, "pkg", arch4s.core.NameValidation.validatePackagePattern) match
      case Right(lit) => '{ arch4s.core.Package.fromValidated(${ Expr(lit) }) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

  def theClassLiteralImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[TypeRoot] =
    checked(sc, "theType", arch4s.core.NameValidation.validateTypeName) match
      case Right(lit) => '{ new TypeRoot(arch4s.core.TypeName.fromValidated(${ Expr(lit) })) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

  def typeNameImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[arch4s.core.TypeName] =
    checked(sc, "typeName", arch4s.core.NameValidation.validateTypeName) match
      case Right(lit) => '{ arch4s.core.TypeName.fromValidated(${ Expr(lit) }) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

  def methodImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[arch4s.core.MethodName] =
    checked(sc, "method", arch4s.core.NameValidation.validateMethodName) match
      case Right(lit) => '{ arch4s.core.MethodName.fromValidated(${ Expr(lit) }) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

  // ---- theType[T] ----

  /** `theType[T]`: for a concrete `T` the model name is computed at compile time (opaque types keep their own name -
    * unlike `ClassTag`, which erases them; primitives map to `scala.Int` etc.; arrays to `scala.Array`; objects to
    * their module name). If `T` is an abstract type parameter (e.g. `theType[A]` inside a generic method or a
    * `foreach`-built rule collection), the name is resolved at runtime via Hearth's runtime-aware
    * `hearth.typename.TypeName[T]` (derived at the call site, so it even prints opaque types correctly) - the enclosing
    * method needs a `using hearth.typename.TypeName[T]`. Applied types like `theType[Foo[A]]` erase statically to `Foo`
    * and need no given.
    */
  def theClassImpl[T: Type]: Expr[TypeRoot] =
    staticModelName(TypeRepr.of[T]) match
      case Some(name) => '{ new TypeRoot(arch4s.core.TypeName.fromValidated(${ Expr(name) })) }
      case None       =>
        scala.quoted.Expr.summon[hearth.typename.TypeName[T]] match
          case Some(tn) =>
            '{ new TypeRoot(arch4s.core.TypeName.fromRuntimePrint($tn.plainPrint)) }
          case None =>
            val shown = TypeRepr.of[T].show
            report.errorAndAbort(
              s"theType[$shown]: the type is not concrete at this call site and no hearth.typename.TypeName is in scope - " +
                s"add a `using hearth.typename.TypeName[$shown]` to the enclosing method (runtime-aware fallback), or use the theType\"...\" literal"
            )

  /** The dependency-model name of a type whose class is known at compile time (applied types erase their arguments,
    * like the model does), or None for abstract types - those take the runtime `ClassTag` fallback.
    */
  private def staticModelName(tpe0: TypeRepr): Option[String] =
    tpe0 match
      // an intersection has no single class; the model records each component separately, so take the left one
      case AndType(l, _) => return staticModelName(l)
      case _             =>
    val sym0 = tpe0.typeSymbol
    // check Opaque BEFORE dealias: dealiasing would erase the opaque type to its underlying class
    if sym0.exists && sym0.flags.is(Flags.Opaque) then Some(normalizeOpaque(sym0.fullName))
    else
      val tpe = tpe0.dealias
      val sym = tpe.typeSymbol
      // a type parameter (or another symbol without a runtime class) must take the runtime ClassTag fallback
      if sym.exists && sym.flags.is(Flags.Param) then None
      else if sym.exists && sym.flags.is(Flags.Module) then Some(normalizeModule(sym.fullName))
      else tpe.classSymbol.filter(_.exists).map(s => normalizeModule(s.fullName))

  /** `com.example.Outer$Inner$` -> `com.example.Outer.Inner` (same normalization as the importer's). */
  private def normalizeModule(fullName: String): String =
    val noModule = if fullName.endsWith("$") then fullName.dropRight(1) else fullName
    var out = noModule.replace("$.", ".").replace('$', '.')
    while out.contains("..") do out = out.replace("..", ".")
    out

  /** Opaque types owned by a module have names like `com.example.Ids$.UserId`; tasty-style is `com.example.Ids.UserId`.
    */
  private def normalizeOpaque(fullName: String): String =
    normalizeModule(fullName.replace("$.", "."))

  // `args` needs no separate check: a single-part StringContext implies zero interpolation arguments
  private def checked(
      sc: Expr[StringContext],
      what: String,
      validate: String => Either[arch4s.core.ValidationErrors, String]
  ): Either[String, String] =
    for
      lit <- literalParts(sc).flatMap {
        case List(single) => Right(single)
        case other        =>
          Left(s"""$what"..." accepts a single string literal, got ${other.size} parts - no interpolation allowed""")
      }
      _ <- validate(lit).left.map(errs =>
        s"""invalid $what"..." literal "$lit":\n${errs.messages.map(m => s"  - $m").mkString("\n")}"""
      )
    yield lit

  /** Extracts the literal parts of a `StringContext("...")` expression. The spliced `'sc` of an extension method
    * arrives as a proxy `Ident`; unwrap it to its defining tree first. Collects string-literal leaves, robust to
    * Inlined/Apply/varargs wrapping.
    */
  private def literalParts(sc: Expr[StringContext]): Either[String, List[String]] =
    def unwrap(t: Term): Term = t match
      case Inlined(_, _, inner) => unwrap(inner)
      case i @ Ident(_)         => scala.util.Try(i.symbol.tree.asInstanceOf[Term]).getOrElse(i)
      case other                => other
    val lits = scala.collection.mutable.ListBuffer.empty[String]
    val traverser = new TreeTraverser:
      override def traverseTree(tree: Tree)(owner: Symbol): Unit =
        tree match
          case Literal(StringConstant(s)) => lits += s
          case _                          => traverseTreeChildren(tree)(owner)
    traverser.traverseTree(unwrap(sc.asTerm))(Symbol.spliceOwner)
    if lits.isEmpty then Left(s"expected a string literal, term=${sc.asTerm.show}") else Right(lits.toList)
end DslMacros

private[arch4s] object DslMacros:
  def pkgImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[arch4s.core.Package] =
    new DslMacros(q).pkgImpl(sc, args)

  def theClassLiteralImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[TypeRoot] =
    new DslMacros(q).theClassLiteralImpl(sc, args)

  def typeNameImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[arch4s.core.TypeName] =
    new DslMacros(q).typeNameImpl(sc, args)

  def methodImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[arch4s.core.MethodName] =
    new DslMacros(q).methodImpl(sc, args)

  def theClassImpl[T: Type](using q: Quotes): Expr[TypeRoot] =
    new DslMacros(q).theClassImpl[T]
end DslMacros
