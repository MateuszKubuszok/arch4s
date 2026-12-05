package arch4s.macros

import scala.quoted.*

/** Macro implementations behind `pkg"..."`, `theClass"..."`, `typeName"..."`, `method"..."` (in `Names.scala`). Built
  * on Hearth's `MacroCommonsScala3` cake; only a string literal is accepted, and it is validated with the shared
  * `arch4s.core.NameValidation` rules - invalid names are compile errors.
  */
final private[macros] class NameMacros(q: Quotes) extends hearth.MacroCommonsScala3(using q):
  // use the native quoted Expr/Type (the Hearth cake's own Expr needs ExprCodec givens we don't need here)
  import scala.quoted.{Expr, Type}
  import quotes.reflect.*

  def pkgImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[arch4s.core.Package] =
    checked(sc, "pkg", arch4s.core.NameValidation.validatePackagePattern) match
      case Right(lit) => '{ arch4s.core.Package.fromValidated(${ Expr(lit) }) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

  def typeNameImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[arch4s.core.TypeName] =
    checked(sc, "typeName", arch4s.core.NameValidation.validateTypeName) match
      case Right(lit) => '{ arch4s.core.TypeName.fromValidated(${ Expr(lit) }) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

  def theClassImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[arch4s.lang.ClassRoot] =
    checked(sc, "theClass", arch4s.core.NameValidation.validateTypeName) match
      case Right(lit) => '{ new arch4s.lang.ClassRoot(arch4s.core.TypeName.fromValidated(${ Expr(lit) })) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

  def methodImpl(sc: Expr[StringContext], args: Expr[Seq[Any]]): Expr[arch4s.core.MethodName] =
    checked(sc, "method", arch4s.core.NameValidation.validateMethodName) match
      case Right(lit) => '{ arch4s.core.MethodName.fromValidated(${ Expr(lit) }) }
      case Left(msg)  => report.errorAndAbort(msg, sc.asTerm.pos)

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
end NameMacros

private[arch4s] object NameMacros:
  def pkgImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[arch4s.core.Package] =
    new NameMacros(q).pkgImpl(sc, args)

  def typeNameImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[arch4s.core.TypeName] =
    new NameMacros(q).typeNameImpl(sc, args)

  def theClassImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[arch4s.lang.ClassRoot] =
    new NameMacros(q).theClassImpl(sc, args)

  def methodImpl(sc: Expr[StringContext], args: Expr[Seq[Any]])(using q: Quotes): Expr[arch4s.core.MethodName] =
    new NameMacros(q).methodImpl(sc, args)
end NameMacros
