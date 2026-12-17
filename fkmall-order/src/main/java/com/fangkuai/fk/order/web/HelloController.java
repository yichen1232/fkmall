package com.fangkuai.fk.order.web;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class HelloController {


    @GetMapping("/{page}.html")
    public String hello(String page) {
        return page;
    }
}
