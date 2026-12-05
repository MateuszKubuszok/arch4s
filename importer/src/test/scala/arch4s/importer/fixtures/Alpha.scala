package arch4s.importer.fixtures.alpha

import arch4s.importer.fixtures.beta.{BetaHelper, BetaRepo}

case class AlphaService(name: String):
  val repo: BetaRepo = BetaRepo()
  def greet: String = repo.find(name) + BetaHelper.suffix
