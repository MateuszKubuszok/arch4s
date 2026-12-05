package com.example.app.service

import com.example.app.infra.db.UserRepository

class UserService(repo: UserRepository):
  def greet(name: String): String = repo.find(name)
