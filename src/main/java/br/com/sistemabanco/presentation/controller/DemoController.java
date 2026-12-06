package br.com.sistemabanco.presentation.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@Hidden
@Profile("deploy & demo")
public class DemoController {
    @GetMapping("/")
    public String abrirDemonstracao() {
        return "redirect:/swagger-ui.html";
    }
}
