package arch4s.importer

import arch4s.core.{Package, PackagePattern, ScalaClasses}

/** Filters what gets imported (the equivalent of ArchUnit's `ImportOption`s).
  *
  * Path filters apply while scanning directories/files; package filters apply to the resulting model, so they also
  * cover classes coming from jars.
  */
final case class ImportOptions(
    includeJars: Boolean = true,
    excludePathSegments: List[String] = Nil,
    excludePackages: List[Package] = Nil,
    onlyPackages: Option[Package] = None
):
  def apply(model: ScalaClasses): ScalaClasses =
    model.filter { c =>
      onlyPackages.forall(p => PackagePattern.matches(p, c.packageName)) &&
      excludePackages.forall(p => !PackagePattern.matches(p, c.packageName))
    }

  private[importer] def includesPath(path: String): Boolean =
    excludePathSegments.forall(seg => !path.contains(seg))
end ImportOptions

object ImportOptions:
  val doNotIncludeJars: ImportOptions = ImportOptions(includeJars = false)

  /** Excludes test output directories and test packages (ArchUnit's `DO_NOT_INCLUDE_TESTS`). */
  val doNotIncludeTests: ImportOptions =
    ImportOptions(
      excludePathSegments = List("test-classes"),
      excludePackages = List(Package("..test.."), Package("..tests.."))
    )

  def excludePackages(patterns: Package*): ImportOptions = ImportOptions(excludePackages = patterns.toList)

  def onlyPackages(pattern: Package): ImportOptions = ImportOptions(onlyPackages = Some(pattern))
end ImportOptions
