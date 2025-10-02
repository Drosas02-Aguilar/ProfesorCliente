
package com.digis01.ClienteEscuela.Configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;
import org.springframework.context.annotation.Configuration;


@Configuration

public class ClientConfiguration {
    
    @Bean
    public RestTemplate restTemplate(){
    
        return new RestTemplate();
    }
            
    
}
