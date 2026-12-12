package com.daw2.barhub.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * A quien le compra el local: la lista de la compra junta por proveedor lo que falta y se le envia por
 * WhatsApp o por correo desde el navegador (BarHub no envia nada por su cuenta). Cada ingrediente y
 * cada producto con unidades puede tener el suyo.
 */
@Entity
@Table(name = "proveedores")
@Getter
@Setter
@NoArgsConstructor
@ToString
@EqualsAndHashCode(of = {"id", "nombre"})
public class Proveedor {

    public static final int MAX_NOMBRE = 60;
    public static final int MAX_TELEFONO = 20;
    public static final int MAX_CORREO = 120;
    public static final int MAX_NOTAS = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, unique = true, length = MAX_NOMBRE)
    private String nombre;

    /** Telefono de WhatsApp, solo cifras y un + delante si lleva prefijo; null si no tiene. */
    @Column(name = "telefono", length = MAX_TELEFONO)
    private String telefono;

    @Column(name = "correo", length = MAX_CORREO)
    private String correo;

    /** Dias de reparto, pedido minimo...: lo que el personal tiene que saber al pedir. */
    @Column(name = "notas", length = MAX_NOTAS)
    private String notas;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
