package learning.notification_service;

import learning.notification_service.mapping.RequestDTO.NotificationRequestDTO;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "ADMIN_USERNAME=test-admin",
        "ADMIN_PASSWORD=test-admin-password"
})
class NotificationServiceApplicationTests {

    @Test
    void contextLoads() {
    }

//    @Test
//    void createNotification(){
//        NotificationRequestDTO notificationRequestDTO = new NotificationRequestDTO();
//        this.when
//    }
}
