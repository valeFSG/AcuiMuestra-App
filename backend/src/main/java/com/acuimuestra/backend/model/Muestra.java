package com.acuimuestra.backend.model;

import jakarta.persistence.*;

@Entity
@Table(name = "muestras", indexes = {
        @Index(name = "idx_muestra_centro", columnList = "centro"),
        @Index(name = "idx_muestra_estado", columnList = "estado")
})
public class Muestra {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 80)
    private String centro;

    @Column(nullable = false, length = 40)
    private String tren;

    @Column(nullable = false, length = 40)
    private String linea;

    @Column(nullable = false, length = 40)
    private String operador;

    @Column(nullable = false)
    private Long fechaHora;

    private boolean horaVerificada = true;

    private int tramoCm;

    private int conteo;

    private Integer conteoMarcado;

    @Column(length = 200)
    private String observaciones;

    private Double calibrePromedioMm;

    private Double pesoGramos;

    @Column(length = 120)
    private String fotoNombre;

    private Boolean tieneFoto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoRevision estado = EstadoRevision.PENDIENTE;

    @Column(length = 500)
    private String comentarioSupervisor;

    @Column(length = 40)
    private String revisadoPor;

    private Long actualizadaEn;

    private Double latitud;

    private Double longitud;

    private Double precisionGpsM;

    private Boolean urgente;

    private Double calibreMinMm;

    private Double calibreMaxMm;

    private Integer enTallaPct;

    private Double pesoTotalKg;

    @Column(columnDefinition = "TEXT")
    private String medicionFoto;

    private Integer duracionSeg;

    private Double pesoEstimadoG;

    private Integer sueltos;

    private Integer individuosPesados;

    private Double pesoIndividuosG;

    private Double calibreDesvMm;

    private Integer tallaCosechaMm;

    private String nombreTrabajador;

    private String tipoMuestreo;

    private String cuelgaPatron;

    private Double largoCuelgaM;

    private Double pesoMallaG;

    private String pesosSubmuestras;

    private Double mermaPesoG;

    private Integer mermaRotos;

    private Integer mermaVacios;

    private Integer mermaOtros;

    private Integer medidos;

    private Double anchoPromedioMm;

    private Integer iaChoritos;

    private Integer iaCholgas;

    private Double iaPorcentajeCholga;

    @Column(length = 10)
    private String iaConfianza;

    @Column(length = 10)
    private String iaCalidad;

    @Column(length = 300)
    private String iaMotivoCalidad;

    @Column(length = 300)
    private String iaRecomendacion;

    @Column(length = 60)
    private String iaModelo;

    @Column(length = 40)
    private String iaAnalizadoPor;

    private Long iaFecha;

    private Integer iaConteoDetector;

    protected Muestra() {}

    public Muestra(String id) {
        this.id = id;
    }

    @PrePersist
    @PreUpdate
    void marcarActualizacion() {
        actualizadaEn = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public String getCentro() { return centro; }
    public void setCentro(String centro) { this.centro = centro; }
    public String getTren() { return tren; }
    public void setTren(String tren) { this.tren = tren; }
    public String getLinea() { return linea; }
    public void setLinea(String linea) { this.linea = linea; }
    public String getOperador() { return operador; }
    public void setOperador(String operador) { this.operador = operador; }
    public Long getFechaHora() { return fechaHora; }
    public void setFechaHora(Long fechaHora) { this.fechaHora = fechaHora; }
    public boolean isHoraVerificada() { return horaVerificada; }
    public void setHoraVerificada(boolean horaVerificada) { this.horaVerificada = horaVerificada; }
    public int getTramoCm() { return tramoCm; }
    public void setTramoCm(int tramoCm) { this.tramoCm = tramoCm; }
    public int getConteo() { return conteo; }
    public void setConteo(int conteo) { this.conteo = conteo; }
    public Integer getConteoMarcado() { return conteoMarcado; }
    public void setConteoMarcado(Integer conteoMarcado) { this.conteoMarcado = conteoMarcado; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public Double getCalibrePromedioMm() { return calibrePromedioMm; }
    public void setCalibrePromedioMm(Double calibrePromedioMm) { this.calibrePromedioMm = calibrePromedioMm; }
    public Double getPesoGramos() { return pesoGramos; }
    public void setPesoGramos(Double pesoGramos) { this.pesoGramos = pesoGramos; }
    public String getFotoNombre() { return fotoNombre; }
    public void setFotoNombre(String fotoNombre) { this.fotoNombre = fotoNombre; }
    public boolean isTieneFoto() { return Boolean.TRUE.equals(tieneFoto); }
    public void setTieneFoto(boolean tieneFoto) { this.tieneFoto = tieneFoto; }
    public EstadoRevision getEstado() { return estado; }
    public void setEstado(EstadoRevision estado) { this.estado = estado; }
    public String getComentarioSupervisor() { return comentarioSupervisor; }
    public void setComentarioSupervisor(String comentarioSupervisor) { this.comentarioSupervisor = comentarioSupervisor; }
    public String getRevisadoPor() { return revisadoPor; }
    public void setRevisadoPor(String revisadoPor) { this.revisadoPor = revisadoPor; }
    public Long getActualizadaEn() { return actualizadaEn; }
    public Double getLatitud() { return latitud; }
    public Double getLongitud() { return longitud; }
    public Double getPrecisionGpsM() { return precisionGpsM; }

    public boolean isUrgente() { return Boolean.TRUE.equals(urgente); }
    public void setUrgente(boolean urgente) { this.urgente = urgente; }

    public Double getCalibreMinMm() { return calibreMinMm; }
    public void setCalibreMinMm(Double calibreMinMm) { this.calibreMinMm = calibreMinMm; }

    public Double getCalibreMaxMm() { return calibreMaxMm; }
    public void setCalibreMaxMm(Double calibreMaxMm) { this.calibreMaxMm = calibreMaxMm; }

    public Integer getEnTallaPct() { return enTallaPct; }
    public void setEnTallaPct(Integer enTallaPct) { this.enTallaPct = enTallaPct; }

    public Double getPesoTotalKg() { return pesoTotalKg; }
    public void setPesoTotalKg(Double pesoTotalKg) { this.pesoTotalKg = pesoTotalKg; }

    public String getMedicionFoto() { return medicionFoto; }
    public void setMedicionFoto(String medicionFoto) { this.medicionFoto = medicionFoto; }

    public Integer getDuracionSeg() { return duracionSeg; }
    public void setDuracionSeg(Integer duracionSeg) { this.duracionSeg = duracionSeg; }
    public Integer getSueltos() { return sueltos; }
    public void setSueltos(Integer sueltos) { this.sueltos = sueltos; }
    public Integer getIndividuosPesados() { return individuosPesados; }
    public void setIndividuosPesados(Integer individuosPesados) { this.individuosPesados = individuosPesados; }
    public Double getPesoIndividuosG() { return pesoIndividuosG; }
    public void setPesoIndividuosG(Double pesoIndividuosG) { this.pesoIndividuosG = pesoIndividuosG; }
    public Double getCalibreDesvMm() { return calibreDesvMm; }
    public void setCalibreDesvMm(Double calibreDesvMm) { this.calibreDesvMm = calibreDesvMm; }
    public Integer getTallaCosechaMm() { return tallaCosechaMm; }
    public void setTallaCosechaMm(Integer tallaCosechaMm) { this.tallaCosechaMm = tallaCosechaMm; }
    public String getNombreTrabajador() { return nombreTrabajador; }
    public void setNombreTrabajador(String nombreTrabajador) { this.nombreTrabajador = nombreTrabajador; }
    public String getTipoMuestreo() { return tipoMuestreo; }
    public void setTipoMuestreo(String tipoMuestreo) { this.tipoMuestreo = tipoMuestreo; }
    public String getCuelgaPatron() { return cuelgaPatron; }
    public void setCuelgaPatron(String cuelgaPatron) { this.cuelgaPatron = cuelgaPatron; }
    public Double getLargoCuelgaM() { return largoCuelgaM; }
    public void setLargoCuelgaM(Double largoCuelgaM) { this.largoCuelgaM = largoCuelgaM; }
    public Double getPesoMallaG() { return pesoMallaG; }
    public void setPesoMallaG(Double pesoMallaG) { this.pesoMallaG = pesoMallaG; }
    public String getPesosSubmuestras() { return pesosSubmuestras; }
    public void setPesosSubmuestras(String pesosSubmuestras) { this.pesosSubmuestras = pesosSubmuestras; }
    public Double getMermaPesoG() { return mermaPesoG; }
    public void setMermaPesoG(Double mermaPesoG) { this.mermaPesoG = mermaPesoG; }
    public Integer getMermaRotos() { return mermaRotos; }
    public void setMermaRotos(Integer mermaRotos) { this.mermaRotos = mermaRotos; }
    public Integer getMermaVacios() { return mermaVacios; }
    public void setMermaVacios(Integer mermaVacios) { this.mermaVacios = mermaVacios; }
    public Integer getMermaOtros() { return mermaOtros; }
    public void setMermaOtros(Integer mermaOtros) { this.mermaOtros = mermaOtros; }
    public Integer getMedidos() { return medidos; }
    public void setMedidos(Integer medidos) { this.medidos = medidos; }
    public Double getAnchoPromedioMm() { return anchoPromedioMm; }
    public void setAnchoPromedioMm(Double anchoPromedioMm) { this.anchoPromedioMm = anchoPromedioMm; }

    public Double getPesoEstimadoG() { return pesoEstimadoG; }
    public void setPesoEstimadoG(Double pesoEstimadoG) { this.pesoEstimadoG = pesoEstimadoG; }

    public void setUbicacionGps(Double latitud, Double longitud, Double precisionGpsM) {
        this.latitud = latitud;
        this.longitud = longitud;
        this.precisionGpsM = precisionGpsM;
    }

    public Integer getIaChoritos() { return iaChoritos; }
    public Integer getIaCholgas() { return iaCholgas; }
    public Double getIaPorcentajeCholga() { return iaPorcentajeCholga; }
    public String getIaConfianza() { return iaConfianza; }
    public String getIaCalidad() { return iaCalidad; }
    public String getIaMotivoCalidad() { return iaMotivoCalidad; }
    public String getIaRecomendacion() { return iaRecomendacion; }
    public String getIaModelo() { return iaModelo; }
    public String getIaAnalizadoPor() { return iaAnalizadoPor; }
    public Long getIaFecha() { return iaFecha; }
    public Integer getIaConteoDetector() { return iaConteoDetector; }

    public void registrarAnalisisIa(int choritos, int cholgas, double porcentajeCholga, String confianza,
                                    String calidad, String motivoCalidad, String recomendacion,
                                    String modelo, String analizadoPor, long fecha, Integer conteoDetector) {
        this.iaChoritos = choritos;
        this.iaCholgas = cholgas;
        this.iaPorcentajeCholga = porcentajeCholga;
        this.iaConfianza = confianza;
        this.iaCalidad = calidad;
        this.iaMotivoCalidad = motivoCalidad;
        this.iaRecomendacion = recomendacion;
        this.iaModelo = modelo;
        this.iaAnalizadoPor = analizadoPor;
        this.iaFecha = fecha;
        this.iaConteoDetector = conteoDetector;
    }

    public Double getDensidadPorMetro() {
        return tramoCm > 0 ? Math.round(conteo * 1000.0 / tramoCm) / 10.0 : null;
    }
}
