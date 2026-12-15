package vn.neu.edu.social;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class SocialApplication {

	private static final String APP_TIME_ZONE = "Asia/Ho_Chi_Minh";

	static {
		TimeZone.setDefault(TimeZone.getTimeZone(APP_TIME_ZONE));
	}

	public static void main(String[] args) {
		TimeZone.setDefault(TimeZone.getTimeZone(APP_TIME_ZONE));
		SpringApplication.run(SocialApplication.class, args);
	}

}
