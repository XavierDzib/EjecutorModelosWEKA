package com.example.lector_model.weka;

import weka.core.Attribute;
import weka.core.Instance;

/**
 * Convierte el texto que escribió el usuario al valor que espera WEKA.
 * Si el dato no es válido lanza IllegalArgumentException con un mensaje claro en español,
 * pensado para mostrarse tal cual en el formulario.
 */
public class ConvertidorValores {

    private ConvertidorValores() {
        // Clase de utilidades: no se instancia
    }

    /**
     * Asigna el valor del usuario a la instancia según el tipo del atributo.
     * Las fechas se revisan antes que los números porque WEKA también las considera numéricas.
     */
    public static void asignarValor(Instance instance, Attribute attr, String valueStr) {
        String valor = valueStr.trim();

        if (attr.isDate()) {
            instance.setValue(attr, convertirFecha(attr, valor));
        } else if (attr.isNumeric()) {
            instance.setValue(attr, convertirNumero(attr.name(), valor));
        } else if (attr.isNominal()) {
            instance.setValue(attr, validarOpcion(attr, valor));
        } else {
            // Texto libre (string): WEKA lo acepta tal cual
            instance.setValue(attr, valor);
        }
    }

    /**
     * Convierte un texto a número. Acepta coma decimal ("5,1" se lee como 5.1).
     */
    public static double convertirNumero(String nombreCampo, String valor) {
        try {
            return Double.parseDouble(normalizarDecimal(valor));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "El campo " + nombreCampo + " debe ser un número, por ejemplo 5.1");
        }
    }

    /**
     * Cambia una coma decimal por punto, solo si es la única coma y no hay punto.
     * Así "5,1" pasa a "5.1", pero "1,234.5" se deja igual y se rechaza después.
     */
    public static String normalizarDecimal(String valor) {
        boolean unaSolaComa = valor.indexOf(',') != -1 && valor.indexOf(',') == valor.lastIndexOf(',');
        if (unaSolaComa && !valor.contains(".")) {
            return valor.replace(',', '.');
        }
        return valor;
    }

    /**
     * Convierte un texto a fecha usando el formato con el que se entrenó el modelo.
     */
    public static double convertirFecha(Attribute attr, String valor) {
        try {
            return attr.parseDate(valor);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "El campo " + attr.name() + " debe ser una fecha con el formato " + attr.getDateFormat());
        }
    }

    /**
     * Revisa que el valor sea una de las opciones que conoce el modelo.
     */
    public static String validarOpcion(Attribute attr, String valor) {
        if (attr.indexOfValue(valor) == -1) {
            throw new IllegalArgumentException(
                    "El campo " + attr.name() + " solo acepta estas opciones: " + listarOpciones(attr));
        }
        return valor;
    }

    /**
     * Devuelve las opciones de un atributo nominal separadas por coma.
     */
    private static String listarOpciones(Attribute attr) {
        StringBuilder opciones = new StringBuilder();
        for (int i = 0; i < attr.numValues(); i++) {
            if (i > 0) {
                opciones.append(", ");
            }
            opciones.append(attr.value(i));
        }
        return opciones.toString();
    }
}
