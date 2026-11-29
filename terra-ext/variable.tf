variable "ec2_name" {
    type = string
  
}

variable "vpc_id" {
    type = string
    default = "vpc-0b082db5b38add3c0"
  
}

variable "ec2_type" {
    type = string
    default = "t2.medium"
}

variable "sg_name" {
    type = string
  
}

variable "aws_region" {
  type = string
}