package vn.neu.edu.social.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Images under /uploads/images/** are served by ImageAssetController so private post, comment,
 * and chat images require a signed URL instead of unauthenticated static access.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
}
