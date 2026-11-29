resource "aws_security_group" "sonar-sg" {
  name        = var.sg_name
  description = "Security group for EKS worker nodes"
  vpc_id      = var.vpc_id

}

resource "aws_vpc_security_group_ingress_rule" "ssh_ports" {
  security_group_id = aws_security_group.sonar-sg.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "tcp"
  from_port         = 22
  to_port           = 22
  description       = "ssh allow"
}

resource "aws_vpc_security_group_ingress_rule" "sonar_ports" {
  security_group_id = aws_security_group.sonar-sg.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "tcp"
  from_port         = 9000
  to_port           = 9000
  description       = "ssh allow"
}

resource "aws_vpc_security_group_egress_rule" "nodes_all_out" {
  security_group_id = aws_security_group.sonar-sg.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
  description       = "allow all outbound traffic"
}



data "aws_ami" "ubuntu" {
  most_recent = true

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd/ubuntu-jammy-22.04-amd64-server-*"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }

  owners = ["099720109477"] # Canonical
}

resource "aws_instance" "sonar-srv" {
  ami           = data.aws_ami.ubuntu.id
  instance_type = var.ec2_type
  security_groups = [resource.aws_security_group.sonar-sg.name]
  user_data              = file("${path.module}/scripts/sonarqube-userdata.sh")

  tags = {
    Name = var.ec2_name
  }

  depends_on = [
    resource.aws_security_group.sonar-sg,

  ]
}

