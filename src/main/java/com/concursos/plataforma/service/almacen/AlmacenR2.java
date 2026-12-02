package com.concursos.plataforma.service.almacen;

import java.io.InputStream;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Guarda los archivos en Cloudflare R2, que habla el mismo idioma que Amazon S3.
 * Necesita: app.r2.cuenta (id de la cuenta de Cloudflare), app.r2.bucket y las dos claves de un token de R2.
 * El bucket debe ser privado: los archivos solo salen a través de la app, que revisa permisos.
 */
@Component
@ConditionalOnProperty(name = "app.storage.tipo", havingValue = "r2")
public class AlmacenR2 implements AlmacenArchivos {

    private static final Logger registro = LoggerFactory.getLogger(AlmacenR2.class);

    private final S3Client cliente;
    private final String bucket;

    /** Hay dos constructores (el otro es para pruebas): con @Autowired le digo a Spring que use este. */
    @Autowired
    public AlmacenR2(@Value("${app.r2.cuenta}") String cuenta,
                     @Value("${app.r2.bucket}") String bucket,
                     @Value("${app.r2.clave-acceso}") String claveAcceso,
                     @Value("${app.r2.clave-secreta}") String claveSecreta) {
        this(S3Client.builder()
                .endpointOverride(URI.create("https://" + cuenta + ".r2.cloudflarestorage.com"))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(claveAcceso, claveSecreta)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build(), bucket);
    }

    /** Para las pruebas: recibe un cliente ya armado. */
    AlmacenR2(S3Client cliente, String bucket) {
        this.cliente = cliente;
        this.bucket = bucket;
    }

    @Override
    public void guardar(String carpeta, String nombre, InputStream datos, long tamano, String tipoContenido) {
        cliente.putObject(pedido -> pedido.bucket(bucket).key(clave(carpeta, nombre)).contentType(tipoContenido),
                RequestBody.fromInputStream(datos, tamano));
    }

    @Override
    public Resource leer(String carpeta, String nombre) {
        try {
            return new InputStreamResource(cliente.getObject(pedido -> pedido.bucket(bucket).key(clave(carpeta, nombre))));
        } catch (NoSuchKeyException noExiste) {
            throw new IllegalArgumentException("El archivo ya no está disponible");
        }
    }

    @Override
    public void borrar(String carpeta, String nombre) {
        try {
            cliente.deleteObject(pedido -> pedido.bucket(bucket).key(clave(carpeta, nombre)));
        } catch (S3Exception fallo) {
            registro.warn("No se pudo borrar {}/{} de R2", carpeta, nombre, fallo);
        }
    }

    static String clave(String carpeta, String nombre) {
        if (nombre.contains("/") || nombre.contains("\\") || nombre.contains("..")) {
            throw new IllegalArgumentException("Ruta de archivo no válida");
        }
        return carpeta + "/" + nombre;
    }
}
