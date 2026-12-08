package com.encore.common.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;


//Sirf Web layer load karo: Db nahi 
@WebMvcTest(GlobalExceptionHandlerTests.FakeController.class)

//test ke andar ki class scan mein nhi aati, isliye khud jodni padti hai
@Import(GlobalExceptionHandlerTests.FakeController.class)
@AutoConfigureMockMvc(addFilters = false)
class GlobalExceptionHandlerTests {
    
    @Autowired
    private MockMvc mockMvc; // bina asli port ke nakli HTTP request
    
    @Test
    void unknownUrlReturns404() throws Exception {
        mockMvc.perform(get("/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Not Found"));
    }

    @Test
    void wrongMethodReturns405() throws Exception {
        // /fake/missing sirg GET leta hai
        mockMvc.perform(post("/fake/missing"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
                
    }

    @Test
    void resourceNotFoundReturns404WithOurMessage() throws Exception {
        mockMvc.perform(get("/fake/missing"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Event 42 not found"));
    }

    @Test
    void invalidBodyReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/fake/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").value("Name is required"));
    }

    @Test
    void unexpectedErrorReturns500WithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fake/crash"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Something went wrong"))
                .andExpect(content().string(not(containsString("secret_table"))));
    }

    //Controllers only for Tests
    @RestController
    static class FakeController {

        record FakeRequest(@NotBlank(message = "Name is required") String name){

        }

        @GetMapping ("/fake/missing")
        void missing(){
            throw new ResourceNotFoundException("Event 42 not found");
        }
        @PostMapping("/fake/validate")
        void validate(@Valid @RequestBody FakeRequest request) {
            // khaali: @Valid fail hoga toh yahan tak aayega hi nahi
        }

        @GetMapping("/fake/crash")
        void crash() {
            throw new IllegalStateException("secret_table is broken");
        }
    }
}
