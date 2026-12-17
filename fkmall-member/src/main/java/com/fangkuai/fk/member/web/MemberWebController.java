package com.fangkuai.fk.member.web;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.member.feign.OrderFeignService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.HashMap;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class MemberWebController {

    private final OrderFeignService orderFeignService;

    @RequestMapping("/memberOrder.html")
    public String memberOrderPage(@RequestParam(value = "pageNum",defaultValue = "1") Integer pageNum,
                                  Model model){
        Map<String,Object> page =new HashMap<>();
        page.put("page",pageNum);
        R r = orderFeignService.listWithItem(page);
        model.addAttribute("orders", r);
        return "orderList"; 
    }
}
