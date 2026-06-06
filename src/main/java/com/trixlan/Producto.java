package com.trixlan;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "producto")
public class Producto extends PanacheEntity {

    @Column(nullable = false)
    public String nombre;

    public String descripcion;

    @Column(nullable = false)
    public Double precio;

    public Integer stock;
}
