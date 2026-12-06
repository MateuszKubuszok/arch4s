package com.example.app.web

trait WebEndpoint:
  def path: String

class DefaultEndpoint extends WebEndpoint:
  def path: String = "/"
