package com.assessment.ussd.loader.ussdeventloader;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;
class UssdEventLoaderApplicationTests {

    @Test
    void applicationClass_hasExpectedBootAnnotations() {
        assertThat(UssdEventLoaderApplication.class.isAnnotationPresent(SpringBootApplication.class)).isTrue();
        assertThat(UssdEventLoaderApplication.class.isAnnotationPresent(EnableScheduling.class)).isTrue();
    }

    @Test
    void applicationMainMethod_hasExpectedSignature() throws NoSuchMethodException {
        Method main = UssdEventLoaderApplication.class.getDeclaredMethod("main", String[].class);

        assertThat(Modifier.isPublic(main.getModifiers())).isTrue();
        assertThat(Modifier.isStatic(main.getModifiers())).isTrue();
        assertThat(main.getReturnType()).isEqualTo(void.class);
    }
}
