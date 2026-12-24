package com.krikbuzz.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the built React SPA (index.html) for client-side routes
 * while leaving /api/**, /ws/**, and static assets untouched.
 */
@Controller
public class SpaController {

    @GetMapping(value = {"/", "/match", "/match/{id}", "/login", "/signup"})
    public String index() {
        return "forward:/index.html";
    }
}
