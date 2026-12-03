package com.example.lector_model.weka;

import weka.clusterers.Clusterer;
import weka.clusterers.DensityBasedClusterer;
import weka.clusterers.EM;
import weka.clusterers.SimpleKMeans;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Traduce la salida "cruda" de un Clusterer de WEKA (un número de clúster)
 * a información entendible: nombre del grupo, probabilidades y avisos.
 */
public class ClusterInterpreter {

    // Nombres que se reconocen como columna de etiqueta (los mismos que oculta MetadataTransformer)
    private static final List<String> NOMBRES_ETIQUETA = List.of("class", "especie", "target", "species");

    // A partir de cuántas desviaciones estándar un valor se considera fuera de lo que conoce el modelo
    private static final double LIMITE_DESVIACIONES = 4.0;

    /**
     * Calcula un nombre para cada clúster usando la columna de etiqueta guardada en el modelo.
     * Devuelve null si el modelo no se entrenó con esa columna o el algoritmo no permite deducirlo.
     */
    public static String[] buildClusterLabels(Clusterer clusterer, Instances structure) {
        Attribute etiqueta = findLabelAttribute(structure);
        if (etiqueta == null) {
            return null;
        }

        try {
            if (clusterer instanceof SimpleKMeans) {
                return labelsFromCentroids((SimpleKMeans) clusterer, etiqueta);
            }
            if (clusterer instanceof DensityBasedClusterer) {
                return labelsFromDensity((DensityBasedClusterer) clusterer, structure, etiqueta);
            }
        } catch (Exception e) {
            // Si WEKA no puede calcularlo, se mantiene el número de clúster como resultado
        }
        return null;
    }

    /**
     * Decide a qué clúster pertenece la instancia. Si es un SimpleKMeans entrenado con la columna
     * de etiqueta y esa columna llega vacía (el formulario la oculta), se ignora al medir distancias;
     * así WEKA no la rellena con el valor más común y no inclina el resultado. En los demás casos
     * se usa la asignación normal de WEKA.
     */
    public static int assignCluster(Clusterer clusterer, Instance instance) throws Exception {
        Attribute etiqueta = findLabelAttribute(instance.dataset());
        if (clusterer instanceof SimpleKMeans && etiqueta != null && instance.isMissing(etiqueta)) {
            return nearestCentroidIgnoringLabel((SimpleKMeans) clusterer, instance, etiqueta);
        }
        return clusterer.clusterInstance(instance);
    }

    /**
     * Arma el texto principal del resultado: "Iris-setosa (clúster 1)" o "Clúster 1" si no hay nombre.
     */
    public static String describeCluster(int clusterIndex, String[] labels) {
        if (labels == null) {
            return "Clúster " + clusterIndex;
        }
        return labels[clusterIndex] + " (clúster " + clusterIndex + ")";
    }

    /**
     * Devuelve el porcentaje de pertenencia a cada clúster, ordenado por número de clúster.
     */
    public static Map<String, Double> getProbabilities(Clusterer clusterer, Instance instance, int clusterIndex, String[] labels) throws Exception {
        // SimpleKMeans no reparte probabilidades: el 100 % va al clúster asignado
        double[] distribucion = (clusterer instanceof SimpleKMeans)
                ? oneHotDistribution(clusterer.numberOfClusters(), clusterIndex)
                : clusterer.distributionForInstance(instance);
        Map<String, Double> probabilidades = new LinkedHashMap<>();

        for (int i = 0; i < distribucion.length; i++) {
            double porcentaje = Math.round(distribucion[i] * 1000) / 10.0; // Un decimal
            probabilidades.put(describeCluster(i, labels), porcentaje);
        }
        return probabilidades;
    }

    /**
     * Revisa si algún valor numérico está muy lejos de lo que el modelo vio al entrenar
     * en el clúster asignado. Solo es posible si el modelo guarda media y desviación (EM, o
     * SimpleKMeans entrenado con -V); en otros casos devuelve una lista vacía.
     */
    public static List<String> findOutOfRangeWarnings(Clusterer clusterer, Instance instance, int clusterIndex) {
        List<String> avisos = new ArrayList<>();
        double[][] estadisticas = getMeansAndStdDevs(clusterer, instance.dataset(), clusterIndex);
        if (estadisticas == null) {
            return avisos;
        }

        for (int i = 0; i < instance.numAttributes(); i++) {
            Attribute attr = instance.attribute(i);
            if (!attr.isNumeric() || instance.isMissing(i) || estadisticas[i] == null || estadisticas[i][1] <= 0) {
                continue;
            }

            double valor = instance.value(i);
            double distancia = Math.abs(valor - estadisticas[i][0]) / estadisticas[i][1];
            if (distancia > LIMITE_DESVIACIONES) {
                avisos.add(attr.name() + " = " + valor + " (lo habitual en este grupo es cerca de "
                        + Math.round(estadisticas[i][0] * 100) / 100.0 + ")");
            }
        }
        return avisos;
    }

    // ---------- Funciones auxiliares ----------

    /**
     * Busca la columna de etiqueta (nominal y con un nombre reconocido) en la estructura del modelo.
     */
    private static Attribute findLabelAttribute(Instances structure) {
        for (int i = 0; i < structure.numAttributes(); i++) {
            Attribute attr = structure.attribute(i);
            if (attr.isNominal() && NOMBRES_ETIQUETA.contains(attr.name().toLowerCase())) {
                return attr;
            }
        }
        return null;
    }

    /**
     * Busca el centroide más cercano sin tomar en cuenta la etiqueta: para medir contra cada
     * centroide, a la copia de la instancia se le pone la misma etiqueta que ese centroide,
     * de modo que esa columna nunca suma distancia.
     */
    private static int nearestCentroidIgnoringLabel(SimpleKMeans kMeans, Instance instance, Attribute etiqueta) {
        Instances centroides = kMeans.getClusterCentroids();
        int mejor = 0;
        double menorDistancia = Double.MAX_VALUE;

        for (int c = 0; c < centroides.numInstances(); c++) {
            Instance centroide = centroides.instance(c);
            Instance copia = (Instance) instance.copy();
            copia.setValue(etiqueta, centroide.value(etiqueta));

            double distancia = kMeans.getDistanceFunction().distance(copia, centroide);
            if (distancia < menorDistancia) {
                menorDistancia = distancia;
                mejor = c;
            }
        }
        return mejor;
    }

    /**
     * Distribución con 100 % en el clúster indicado y 0 % en los demás.
     */
    private static double[] oneHotDistribution(int numClusters, int clusterIndex) {
        double[] distribucion = new double[numClusters];
        distribucion[clusterIndex] = 1.0;
        return distribucion;
    }

    /**
     * SimpleKMeans guarda un centroide por clúster; en atributos nominales el centroide es el valor más frecuente.
     */
    private static String[] labelsFromCentroids(SimpleKMeans kMeans, Attribute etiqueta) {
        Instances centroides = kMeans.getClusterCentroids();
        String[] labels = new String[centroides.numInstances()];

        for (int i = 0; i < labels.length; i++) {
            labels[i] = centroides.instance(i).stringValue(etiqueta.index());
        }
        return labels;
    }

    /**
     * Para modelos de densidad (como EM): para cada valor de la etiqueta se pregunta al modelo
     * a qué clúster pertenecería, y a cada clúster se le asigna el valor con más peso.
     */
    private static String[] labelsFromDensity(DensityBasedClusterer clusterer, Instances structure, Attribute etiqueta) throws Exception {
        int numClusters = clusterer.numberOfClusters();
        double[][] pesos = new double[numClusters][etiqueta.numValues()];

        for (int v = 0; v < etiqueta.numValues(); v++) {
            Instance soloEtiqueta = buildLabelOnlyInstance(structure, etiqueta, v);
            double[] distribucion = clusterer.distributionForInstance(soloEtiqueta);
            double densidad = Math.exp(clusterer.logDensityForInstance(soloEtiqueta));

            for (int c = 0; c < numClusters; c++) {
                pesos[c][v] = distribucion[c] * densidad;
            }
        }

        String[] labels = new String[numClusters];
        for (int c = 0; c < numClusters; c++) {
            labels[c] = etiqueta.value(indexOfMax(pesos[c]));
        }
        return labels;
    }

    /**
     * Crea una fila donde todo es desconocido excepto la etiqueta.
     */
    private static Instance buildLabelOnlyInstance(Instances structure, Attribute etiqueta, int valor) {
        Instance instance = new DenseInstance(structure.numAttributes());
        instance.setDataset(structure);
        for (int i = 0; i < structure.numAttributes(); i++) {
            instance.setMissing(i);
        }
        instance.setValue(etiqueta, valor);
        return instance;
    }

    /**
     * Devuelve, por atributo, {media, desviación} del clúster indicado, o null si el modelo no los guarda.
     */
    private static double[][] getMeansAndStdDevs(Clusterer clusterer, Instances structure, int clusterIndex) {
        if (clusterer instanceof EM) {
            return ((EM) clusterer).getClusterModelsNumericAtts()[clusterIndex];
        }

        if (clusterer instanceof SimpleKMeans) {
            SimpleKMeans kMeans = (SimpleKMeans) clusterer;
            if (kMeans.getClusterStandardDevs() == null) {
                return null; // Se entrenó sin la opción -V
            }
            Instance centroide = kMeans.getClusterCentroids().instance(clusterIndex);
            Instance desviaciones = kMeans.getClusterStandardDevs().instance(clusterIndex);

            double[][] estadisticas = new double[structure.numAttributes()][];
            for (int i = 0; i < structure.numAttributes(); i++) {
                if (structure.attribute(i).isNumeric()) {
                    estadisticas[i] = new double[] { centroide.value(i), desviaciones.value(i) };
                }
            }
            return estadisticas;
        }
        return null;
    }

    private static int indexOfMax(double[] valores) {
        int mejor = 0;
        for (int i = 1; i < valores.length; i++) {
            if (valores[i] > valores[mejor]) {
                mejor = i;
            }
        }
        return mejor;
    }
}
