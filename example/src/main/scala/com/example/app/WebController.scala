package com.example.app.web

import arch4s.core.publicApi
import com.example.app.service.UserService

@publicApi
class WebController(service: UserService):
  def handle(name: String): String = service.greet(name)
