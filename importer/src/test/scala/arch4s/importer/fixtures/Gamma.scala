package arch4s.importer.fixtures.gamma

class marker extends scala.annotation.Annotation

trait GammaTrait

@marker
class GammaImpl extends GammaTrait:
  def value: Int = 42

  @throws[IllegalArgumentException]
  def parse(input: Any): Int =
    if input.isInstanceOf[String] then input.asInstanceOf[String].length else -1
