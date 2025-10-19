package ru.practicum.java.frontui.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import ru.practicum.java.frontui.dto.LoginRequestDto;

@Controller
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    @Value("${account-service.general-url}")
    private String accountServiceUrl;

    private final RestTemplate restTemplate;
    private final MeterRegistry registry;


    @GetMapping("/login")
    public String login() {
        MDC.put("event", "ui_login_page");
        MDC.put("page", "login");
        log.info("Открыта страница логина");
        MDC.clear();
        return "login";
    }

    @PostMapping("/process-login")
    public String login(@RequestParam("username") String username,
                        @RequestParam("password") String password,
                        HttpServletResponse response,
                        Model model) {
        MDC.put("event", "ui_login_attempt");
        MDC.put("action", "login");
        MDC.put("username", username);
        try {
            LoginRequestDto dto = new LoginRequestDto(username, password);

            ResponseEntity<String> accountServiceResponse = restTemplate.postForEntity(
                    accountServiceUrl + "/auth/login",
                    dto,
                    String.class
            );

            String jwt = new ObjectMapper()
                    .readTree(accountServiceResponse.getBody())
                    .get("token")
                    .asText();

            Cookie cookie = new Cookie("JWT", jwt);
            cookie.setHttpOnly(true);
            cookie.setPath("/");
            cookie.setMaxAge(24 * 60 * 60); // 1 day
            response.addCookie(cookie);

            registry.counter("ui_login_total", "username", username, "result", "success").increment();
            log.info("Логин успешен");
            MDC.put("result", "success");
            return "redirect:/home";
        } catch (HttpClientErrorException e) {
            MDC.put("result", "failure");
            log.warn("Логин отклонён: {}", e.getStatusCode());
            registry.counter("ui_login_total", "username", username, "result", "failure").increment();
            model.addAttribute("error", e.getResponseBodyAsString());
            return "login";
        } catch (JsonProcessingException e) {
            MDC.put("result", "failure");
            log.error("Ошибка обработки ответа при логине", e);
            registry.counter("ui_login_total", "username", username, "result", "failure").increment();
            model.addAttribute("error", e.getMessage());
            return "login";
        } finally {
            MDC.clear();
        }
    }

    @GetMapping("/logout")
    public String logout() {
        MDC.put("event", "ui_logout_page");
        MDC.put("page", "logout");
        log.info("Открыта страница логаута");
        MDC.clear();
        return "logout";
    }

}
