package com.trixlan;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.*;
import static org.hamcrest.Matchers.*;

@QuarkusTest
public class ProductoResourceTest {

    @Test
    public void testListarProductos() {
        given()
            .when().get("/productos")
            .then()
            .statusCode(200)
            .contentType(ContentType.JSON);
    }

    @Test
    public void testContarProductos() {
        given()
            .when().get("/productos/count")
            .then()
            .statusCode(200);
    }

    @Test
    public void testCrearProducto() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                {
                  "nombre": "Laptop Test",
                  "descripcion": "Producto de prueba",
                  "precio": 9999.99,
                  "stock": 5
                }
                """)
            .when().post("/productos")
            .then()
            .statusCode(201)
            .body("nombre", is("Laptop Test"))
            .body("precio", is(9999.99f))
            .body("id", notNullValue());
    }

    @Test
    public void testObtenerProductoNoExistente() {
        given()
            .when().get("/productos/99999")
            .then()
            .statusCode(404);
    }

    @Test
    public void testHealthCheck() {
        given()
            .when().get("/health")
            .then()
            .statusCode(200)
            .body("status", is("UP"));
    }
}
