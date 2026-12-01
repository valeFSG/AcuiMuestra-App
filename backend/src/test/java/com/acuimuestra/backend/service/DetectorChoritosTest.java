package com.acuimuestra.backend.service;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetectorChoritosTest {

    private static float[][] salida(float[]... cajas) {
        float[][] s = new float[5][cajas.length];
        for (int i = 0; i < cajas.length; i++) {
            for (int f = 0; f < 5; f++) s[f][i] = cajas[i][f];
        }
        return s;
    }

    @Test
    void filtraPorConfianzaYEliminaDuplicados() {
        float[][] s = salida(
                new float[]{100, 100, 40, 20, 0.9f},
                new float[]{102, 101, 40, 20, 0.8f},
                new float[]{300, 300, 40, 20, 0.7f},
                new float[]{500, 500, 40, 20, 0.1f}
        );
        assertEquals(2, DetectorChoritos.contarDetecciones(s, 0.25f, 0.4f));
        assertEquals(3, DetectorChoritos.contarDetecciones(s, 0.05f, 0.4f));
    }

    @Test
    void solapamientoDeCajas() {
        assertEquals(1f, DetectorChoritos.solapamiento(new float[]{0, 0, 10, 10}, new float[]{0, 0, 10, 10}), 1e-6);
        assertEquals(0f, DetectorChoritos.solapamiento(new float[]{0, 0, 10, 10}, new float[]{20, 20, 30, 30}), 1e-6);
        assertEquals(0f, DetectorChoritos.solapamiento(new float[]{0, 0, 0, 0}, new float[]{0, 0, 0, 0}), 1e-6);
    }

    @Test
    void preparaUnaEntradaCuadradaConRelleno() {
        BufferedImage img = new BufferedImage(1600, 800, BufferedImage.TYPE_INT_RGB);
        float[] datos = DetectorChoritos.preparar(img);
        int lado = DetectorChoritos.LADO;
        assertEquals(3 * lado * lado, datos.length);
        assertEquals(114 / 255f, datos[0], 1e-6);
        assertEquals(0f, datos[(lado / 2) * lado + lado / 2], 1e-6);
    }

    @Test
    void conElModeloRealUnaFotoVaciaCasiNoDetectaNada() throws IOException {
        DetectorChoritos detector = new DetectorChoritos(0.25f, 0.4f, "modelos/choritos_aldemar_v5_3.onnx");
        BufferedImage blanca = new BufferedImage(640, 480, BufferedImage.TYPE_INT_RGB);
        var g = blanca.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, 640, 480);
        g.dispose();
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(blanca, "jpg", salida);
        Integer conteo = detector.contar(salida.toByteArray());
        assertNotNull(conteo, "El modelo ONNX debería cargarse");
        assertTrue(conteo <= 1, "Una foto en blanco no debería tener choritos: " + conteo);
    }

    @Test
    void sinModeloOFotoInvalidaDevuelveNulo() {
        assertNull(new DetectorChoritos(0.25f, 0.4f, "modelos/no_existe.onnx").contar(new byte[]{1, 2, 3}));
        assertNull(new DetectorChoritos(0.25f, 0.4f, "modelos/no_existe.onnx").contar(jpegNegro()));
    }

    private static byte[] jpegNegro() {
        try {
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "jpg", salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
