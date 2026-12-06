package com.example.app.legacy

import arch4s.core.publicApi
import com.example.app.domain.Ids
import com.example.app.infra.db.UserRepository

/** Deliberate violator: a @publicApi type in its own package that reaches into @internal infra. */
@publicApi
class LegacyReport(repo: UserRepository):
  def dump: String = repo.find(Ids.parse("x")).toString
