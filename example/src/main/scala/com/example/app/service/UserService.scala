package com.example.app.service

import com.example.app.domain.Ids
import com.example.app.infra.db.UserRepository

class UserService(repo: UserRepository):
  def greet(id: Ids.UserId): String =
    repo.find(id).map(_.trim).getOrElse("hi")

object UserServiceOps:
  extension (id: Ids.UserId) def describe: String = "user:" + id.toString
