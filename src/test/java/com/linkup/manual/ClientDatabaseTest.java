package com.linkup.manual;

import com.linkup.client.ClientDatabase;

public class ClientDatabaseTest {

    public static void main(String[] args) {

        System.out.println("==============================");
        System.out.println("CLIENT DATABASE TEST");
        System.out.println("==============================");

        new ClientDatabase("Ahmed");

        new ClientDatabase("Dana");

        new ClientDatabase("Omar");

        System.out.println("==============================");
        System.out.println("ALL CLIENT DATABASES CREATED");
        System.out.println("==============================");
    }
}