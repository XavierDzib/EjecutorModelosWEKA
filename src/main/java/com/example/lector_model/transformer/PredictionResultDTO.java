package com.example.lector_model.transformer;

import java.util.List;
import java.util.Map;

public class PredictionResultDTO {
    private String resultado; // Texto principal que verá el usuario (clase o clúster)
    private Map<String, Double> probabilidades; // Porcentaje por clúster (null si no aplica)
    private List<String> avisos; // Advertencias sobre los datos ingresados (vacía si no hay)

    // Constructor para resultados simples (clasificación)
    public PredictionResultDTO(String resultado) {
        this.resultado = resultado;
        this.probabilidades = null;
        this.avisos = List.of();
    }

    // Constructor para resultados con detalle (clustering)
    public PredictionResultDTO(String resultado, Map<String, Double> probabilidades, List<String> avisos) {
        this.resultado = resultado;
        this.probabilidades = probabilidades;
        this.avisos = avisos;
    }

    // Getters y Setters (Obligatorios para que Spring los convierta a JSON)
    public String getResultado() { return resultado; }
    public void setResultado(String resultado) { this.resultado = resultado; }

    public Map<String, Double> getProbabilidades() { return probabilidades; }
    public void setProbabilidades(Map<String, Double> probabilidades) { this.probabilidades = probabilidades; }

    public List<String> getAvisos() { return avisos; }
    public void setAvisos(List<String> avisos) { this.avisos = avisos; }
}
