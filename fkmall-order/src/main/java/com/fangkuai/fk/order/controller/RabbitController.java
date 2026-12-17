package com.fangkuai.fk.order.controller;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RabbitController {

    RabbitTemplate rabbitTemplate;
}
