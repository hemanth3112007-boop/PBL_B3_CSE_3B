package com.skillloop.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaForwardController {

    @GetMapping(value = {
        "/",
        "/signin",
        "/skyline",
        "/portfolio",
        "/gap-engine",
        "/sheet-tracker",
        "/jd-matcher",
        "/resume-checker",
        "/outcomes-tracker",
        "/analytics-hub",
        "/trainee-hub",
        "/claims-hub",
        "/admin-hub",
        "/admin-resume-intel",
        "/employer-hub",
        "/institute-hub"
    })
    public String forwardSpaRoutes() {
        return "forward:/index.html";
    }
}
