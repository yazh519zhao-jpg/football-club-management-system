package com.football;

/**
 * Non-Application entry point used when launching the packaged executable JAR
 * (avoids JavaFX module-path startup errors with maven-shade-plugin).
 */
public class Launcher {

    public static void main(String[] args) {
        MainApp.main(args);
    }
}
