package com.example.app.infra.db

class UserRepository:
  def find(name: String): String = s"Hello, $name"
