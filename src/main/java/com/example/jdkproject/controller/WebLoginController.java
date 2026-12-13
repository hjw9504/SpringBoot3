package com.example.jdkproject.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
public class WebLoginController {
    @GetMapping("/web/login")
    public String login(@RequestParam(defaultValue = "/user/info") String returnTo) {
        // Accept only local paths. A configured reverse proxy can serve the UI on the same origin.
        if (!returnTo.matches("/[a-zA-Z0-9_/-]*") || returnTo.startsWith("//") || returnTo.equals("/web/login")) {
            return "redirect:/user/info";
        }
        return "redirect:" + returnTo;
    }

}
