package com.example.app.web

import arch4s.core.publicApi
import com.example.app.domain.Ids
import com.example.app.service.{UserService, UserServiceOps}

@publicApi
class WebController(service: UserService):
  import UserServiceOps.describe

  def handle(raw: String): String =
    val id = Ids.parse(raw)
    service.greet(id) + id.describe
