package org.miniotesting;

import org.miniotesting.cli.MinioCliApplication;

public class Main {
    public static void main(String[] args) {
        MinioCliApplication app = new MinioCliApplication();
        app.run(args);
    }
}