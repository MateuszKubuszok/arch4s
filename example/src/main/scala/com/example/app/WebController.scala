package com.example.app.web

import com.example.app.service.UserService

class WebController(service: UserService):
  def handle(name: String): String = service.greet(name)
