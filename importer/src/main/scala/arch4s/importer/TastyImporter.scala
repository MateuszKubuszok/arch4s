package arch4s.importer

import arch4s.core.{ClassFlag, ScalaClasses}

import java.io.File
import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*
import scala.quoted.Quotes
import scala.tasty.inspector.{Inspector, Tasty, TastyInspector}

/** Imports Scala 3 code into the arch4s model by reading `.tasty` files with a
  * [[scala.tasty.inspector.TastyInspector]]. Works on any Scala 3 backend (JVM, Scala.js, Scala Native) because all of
  * them emit `.tasty` files.
  *
  * The inspector must run with the same Scala 3 version that produced the tasty files, and needs `scala3-compiler` on
  * the runtime classpath (this module declares it as a dependency for that reason).
  *
  * Typical usage from a forked test JVM:
  * {{{
  * val classes = TastyImporter.importSystemProperty("arch4s.tastyClasspath")
  * }}}
  */
object TastyImporter:
  val defaultClasspathProperty = "arch4s.tastyClasspath"

  def empty: ScalaClasses = ScalaClasses(Nil)

  /** Imports all `.tasty` files found under the given paths. Each path may be a directory (searched recursively), a
    * single `.tasty` file, or a jar/zip containing `.tasty` files.
    */
  def importPaths(paths: Seq[Path], options: ImportOptions = ImportOptions()): ScalaClasses =
    val collector = new Collector
    val (archives, rest) = paths.partition(p => Files.isRegularFile(p) && isArchive(p))
    val tastyFiles = rest.flatMap:
      case p if Files.isDirectory(p)                                    => walkTasty(p).filter(options.includesPath)
      case p if Files.isRegularFile(p) && p.toString.endsWith(".tasty") =>
        if options.includesPath(p.toString) then List(p.toString) else Nil
      case _ => Nil
    if tastyFiles.nonEmpty then TastyInspector.inspectTastyFiles(tastyFiles.toList)(collector)
    val jars = if options.includeJars then archives else Nil
    jars.foreach(a => TastyInspector.inspectTastyFilesInJar(a.toString)(collector))
    options(ScalaClasses(collector.result()))

  /** Imports from a `pathSeparator`-joined classpath string of directories/jars. */
  def importClasspath(classpath: String, options: ImportOptions = ImportOptions()): ScalaClasses =
    importPaths(classpath.split(File.pathSeparator).filter(_.nonEmpty).map(s => Path.of(s)).toSeq, options)

  /** Imports from the classpath stored in the given system property (wired up by the build, e.g.
    * `Test / javaOptions += s"-Darch4s.tastyClasspath=$${(Test / fullClasspath).value...}"`).
    */
  def importSystemProperty(name: String = defaultClasspathProperty): ScalaClasses =
    Option(System.getProperty(name)).filter(_.nonEmpty) match
      case Some(cp) => importClasspath(cp)
      case None     => empty

  /** Imports from `java.class.path` (works when tests are forked with a plain classpath). */
  def importJavaClassPath(): ScalaClasses =
    importClasspath(System.getProperty("java.class.path", ""))

  private def isArchive(p: Path): Boolean =
    val n = p.toString.toLowerCase
    n.endsWith(".jar") || n.endsWith(".zip")

  private def walkTasty(dir: Path): List[String] =
    val stream = Files.walk(dir)
    try stream.iterator().asScala.filter(_.toString.endsWith(".tasty")).map(_.toString).toList
    finally stream.close()
end TastyImporter

private class Collector extends Inspector:
  private val classes = scala.collection.mutable.LinkedHashMap[String, arch4s.core.ScalaClass]()

  def result(): List[arch4s.core.ScalaClass] = classes.values.toList

  def inspect(using q: Quotes)(tastys: List[Tasty[q.type]]): Unit =
    import q.reflect.*
    for tasty <- tastys do
      val finder = new TreeTraverser:
        override def traverseTree(tree: Tree)(owner: Symbol): Unit =
          tree match
            case cd: ClassDef =>
              val cls = ClassBuilder.build(cd)
              // a class and its companion object share the normalized name `X`;
              // prefer the real class over the synthetic module class
              classes.get(cls.ref.fullName) match
                case None       => classes(cls.ref.fullName) = cls
                case Some(prev) =>
                  if cls.flags(ClassFlag.Object) && !prev.flags(ClassFlag.Object) then ()
                  else classes(cls.ref.fullName) = cls
            case _ =>
          traverseTreeChildren(tree)(owner)
      finder.traverseTree(tasty.ast)(Symbol.noSymbol)
end Collector
