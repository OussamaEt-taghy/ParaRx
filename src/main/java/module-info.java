module oussama.pararx {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires com.dlsc.formsfx;
    requires net.synedra.validatorfx;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.bootstrapfx.core;

    requires java.naming;
    requires com.zaxxer.hikari;
    requires org.hibernate.orm.core;
    requires org.hibernate.validator;
    requires org.mapstruct;
    requires jakarta.persistence;
    requires static lombok;
    requires jakarta.validation;
    requires jbcrypt;
    requires org.slf4j;

    opens oussama.pararx to javafx.fxml;
    opens oussama.pararx.entities to org.hibernate.orm.core;
    opens oussama.pararx.dtos to javafx.fxml;
    opens oussama.pararx.controllers to javafx.fxml;
    opens oussama.pararx.services to javafx.fxml;

    exports oussama.pararx;
    exports oussama.pararx.entities;
    exports oussama.pararx.dtos;
    exports oussama.pararx.controllers;
    exports oussama.pararx.services;
    exports oussama.pararx.repositories;
    exports oussama.pararx.mappers;
    exports oussama.pararx.utils;
    exports oussama.pararx.enums;
    exports oussama.pararx.dtos.user;
    opens oussama.pararx.dtos.user to javafx.fxml;
}