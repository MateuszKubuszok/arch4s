package com.example.app.infra.db

import arch4s.core.internal
import com.example.app.domain.{Ids, Repository}

@internal
class UserRepository extends Repository[Ids.UserId]:
  private val schema = new Schema

  def find(id: Ids.UserId): Option[String] =
    Some(schema.render(id))

private[db] class Schema:
  def render(id: Ids.UserId): String = id.toString
