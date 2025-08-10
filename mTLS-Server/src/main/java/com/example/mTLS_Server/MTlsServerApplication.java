package com.example.mTLS_Server;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.env.Environment;

@SpringBootApplication
public class MTlsServerApplication {

	@Autowired
	static Environment env;
	public static void main(String[] args) {


		SpringApplication.run(MTlsServerApplication.class, args);


	}

}
