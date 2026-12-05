package arch4s.importer.fixtures.gamma

class marker extends scala.annotation.Annotation

trait GammaTrait

@marker
class GammaImpl extends GammaTrait:
  def value: Int = 42
