package org.opresilience.coe.bdd;

import org.opresilience.coe.CoeApplication;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@CucumberContextConfiguration
@SpringBootTest(classes = CoeApplication.class)
@AutoConfigureMockMvc
public class CucumberSpringConfiguration {
}
