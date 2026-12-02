package com.acuimuestra.backend.service;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cuenta choritos con el modelo de detección YOLO entrenado con fotos de Aldemar
 * (Mussel IA V5.3 piloto, exportado a ONNX). Corre dentro del backend con ONNX Runtime, sin Python.
 * Si el modelo no se puede cargar, devuelve null y el análisis con IA sigue funcionando.
 */
@Component
public class DetectorChoritos {

    static final int LADO = 800;
    private static final int RELLENO = 114;
    private static final Logger log = LoggerFactory.getLogger(DetectorChoritos.class);

    private final float confianza;
    private final float iou;
    private final String recurso;
    private OrtEnvironment entorno;
    private OrtSession sesion;
    private boolean fallo;

    public DetectorChoritos(@Value("${acuimuestra.detector.confianza:0.25}") float confianza,
                            @Value("${acuimuestra.detector.iou:0.4}") float iou,
                            @Value("${acuimuestra.detector.modelo:modelos/choritos_aldemar_v5_3.onnx}") String recurso) {
        this.confianza = confianza;
        this.iou = iou;
        this.recurso = recurso;
    }

    public Integer contar(byte[] foto) {
        try {
            BufferedImage imagen = ImageIO.read(new ByteArrayInputStream(foto));
            if (imagen == null) return null;
            OrtSession s = sesion();
            if (s == null) return null;
            String entrada = s.getInputNames().iterator().next();
            try (OnnxTensor tensor = OnnxTensor.createTensor(entorno, FloatBuffer.wrap(preparar(imagen)), new long[]{1, 3, LADO, LADO});
                 OrtSession.Result resultado = s.run(Map.of(entrada, tensor))) {
                float[][][] salida = (float[][][]) resultado.get(0).getValue();
                return contarDetecciones(salida[0], confianza, iou);
            }
        } catch (Exception | LinkageError e) {
            log.warn("El detector de choritos no pudo analizar la foto: {}", e.toString());
            return null;
        }
    }

    private synchronized OrtSession sesion() {
        if (sesion != null || fallo) return sesion;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(recurso)) {
            if (in == null) {
                fallo = true;
                log.warn("No se encontró el modelo del detector: {}", recurso);
                return null;
            }
            entorno = OrtEnvironment.getEnvironment();
            OrtSession.SessionOptions opciones = new OrtSession.SessionOptions();
            opciones.setIntraOpNumThreads(1);
            opciones.setInterOpNumThreads(1);
            opciones.setCPUArenaAllocator(false);
            opciones.setMemoryPatternOptimization(false);
            sesion = entorno.createSession(in.readAllBytes(), opciones);
            log.info("Detector de choritos activo (modelo {})", recurso);
        } catch (Exception | LinkageError e) {
            fallo = true;
            log.warn("No se pudo cargar el detector de choritos: {}", e.toString());
        }
        return sesion;
    }

    /** Ajusta la foto a 800x800 sin deformarla (relleno gris) y la pasa a RGB normalizado en formato CHW. */
    static float[] preparar(BufferedImage original) {
        double escala = Math.min((double) LADO / original.getWidth(), (double) LADO / original.getHeight());
        int ancho = (int) Math.round(original.getWidth() * escala);
        int alto = (int) Math.round(original.getHeight() * escala);
        BufferedImage lienzo = new BufferedImage(LADO, LADO, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = lienzo.createGraphics();
        g.setColor(new java.awt.Color(RELLENO, RELLENO, RELLENO));
        g.fillRect(0, 0, LADO, LADO);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(original, (LADO - ancho) / 2, (LADO - alto) / 2, ancho, alto, null);
        g.dispose();
        int plano = LADO * LADO;
        float[] datos = new float[3 * plano];
        int[] pixeles = lienzo.getRGB(0, 0, LADO, LADO, null, 0, LADO);
        for (int i = 0; i < plano; i++) {
            int p = pixeles[i];
            datos[i] = ((p >> 16) & 0xff) / 255f;
            datos[plano + i] = ((p >> 8) & 0xff) / 255f;
            datos[2 * plano + i] = (p & 0xff) / 255f;
        }
        return datos;
    }

    /** Salida YOLO [5][N]: cx, cy, ancho, alto y confianza. Filtra por confianza y elimina duplicados (NMS). */
    static int contarDetecciones(float[][] salida, float confianza, float iou) {
        int n = salida[4].length;
        List<float[]> cajas = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            float puntaje = salida[4][i];
            if (puntaje < confianza) continue;
            float cx = salida[0][i], cy = salida[1][i], w = salida[2][i], h = salida[3][i];
            cajas.add(new float[]{cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, puntaje});
        }
        cajas.sort((a, b) -> Float.compare(b[4], a[4]));
        List<float[]> elegidas = new ArrayList<>();
        for (float[] caja : cajas) {
            boolean duplicada = false;
            for (float[] otra : elegidas) {
                if (solapamiento(caja, otra) > iou) {
                    duplicada = true;
                    break;
                }
            }
            if (!duplicada) elegidas.add(caja);
        }
        return elegidas.size();
    }

    static float solapamiento(float[] a, float[] b) {
        float ix = Math.max(0, Math.min(a[2], b[2]) - Math.max(a[0], b[0]));
        float iy = Math.max(0, Math.min(a[3], b[3]) - Math.max(a[1], b[1]));
        float inter = ix * iy;
        float union = (a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - inter;
        return union <= 0 ? 0 : inter / union;
    }
}
