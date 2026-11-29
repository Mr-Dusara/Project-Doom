output "public_ip" {
  value = resource.aws_instance.sonar-srv.public_ip
}