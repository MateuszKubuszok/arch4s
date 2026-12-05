package arch4s.importer.fixtures.pub

import arch4s.core.{internal, publicApi}

@publicApi
class ApiService:
  def run: Int = 1

@internal
class SecretHelper:
  def hide: String = "x"
