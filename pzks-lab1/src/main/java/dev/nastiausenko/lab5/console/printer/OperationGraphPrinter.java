package dev.nastiausenko.lab5.console.printer;

import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.graph.OperationType;
import guru.nidi.graphviz.attribute.Color;
import guru.nidi.graphviz.attribute.Font;
import guru.nidi.graphviz.attribute.Label;
import guru.nidi.graphviz.attribute.Rank;
import guru.nidi.graphviz.attribute.Shape;
import guru.nidi.graphviz.attribute.Style;
import guru.nidi.graphviz.engine.Format;
import guru.nidi.graphviz.engine.Graphviz;
import guru.nidi.graphviz.engine.GraphvizCmdLineEngine;
import guru.nidi.graphviz.model.MutableGraph;
import guru.nidi.graphviz.model.MutableNode;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static guru.nidi.graphviz.model.Factory.mutGraph;
import static guru.nidi.graphviz.model.Factory.mutNode;

public final class OperationGraphPrinter {
    private static final String FILE_NAME = "operation-graph-compact.svg";
    private static final int RENDER_TIMEOUT_SECONDS = 20;

    private static final String ID_HEADER = "ID";
    private static final String OPERATION_HEADER = "Операція";
    private static final String DEPENDENCY_HEADER = "Залежності";
    private static final String NO_DEPENDENCIES = "—";

    public void printTable(OperationGraph graph, PrintStream out) {
        out.println();
        tableLines(graph).forEach(out::println);
    }

    public List<String> tableLines(OperationGraph graph) {
        List<Operation> operations = graph.operations();

        if (operations.isEmpty()) {
            return List.of("Після оптимізації операцій немає.");
        }

        int idWidth = Math.max(ID_HEADER.length(),
                operations.stream().mapToInt(operation ->
                        Operation.label(operation.id()).length()).max().orElse(0));

        int operationWidth = Math.max(OPERATION_HEADER.length(),
                operations.stream().mapToInt(operation ->
                        operation.expression().length()).max().orElse(0));

        String rowFormat = "%-" + idWidth + "s | %-" + operationWidth + "s | %s";
        String separator = "-".repeat(idWidth) + "-+-" + "-".repeat(operationWidth)
                + "-+-" + "-".repeat(DEPENDENCY_HEADER.length());

        List<String> lines = new ArrayList<>(operations.size() + 2);
        lines.add(rowFormat.formatted(ID_HEADER, OPERATION_HEADER, DEPENDENCY_HEADER));
        lines.add(separator);

        for (Operation operation : operations) {
            lines.add(rowFormat.formatted(Operation.label(operation.id()), operation.expression(), formatDependencies(operation)));
        }
        return lines;
    }

    private String formatDependencies(Operation operation) {
        if (operation.dependencies().isEmpty()) {
            return NO_DEPENDENCIES;
        }

        return operation.dependencies().stream().map(Operation::label).collect(Collectors.joining(", "));
    }

    public Path save(OperationGraph graph, SystemConfig config, Path directory) throws IOException {
        Files.createDirectories(directory);

        Path svg = directory.resolve(FILE_NAME);
        MutableGraph model = buildGraphvizModel(graph, config);

        try (var engine = new GraphvizCmdLineEngine()) {
            Graphviz.useEngine(engine.timeout(RENDER_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            Graphviz.fromGraph(model).render(Format.SVG).toFile(svg.toFile());
        } finally {
            Graphviz.releaseEngine();
        }

        return svg;
    }

    private MutableGraph buildGraphvizModel(OperationGraph graph, SystemConfig config) {
        MutableGraph model = createGraph();
        Map<Integer, MutableNode> nodes = new LinkedHashMap<>();

        for (Operation operation : graph.operations()) {
            MutableNode node = createNode(operation, config);
            nodes.put(operation.id(), node);
            model.add(node);
        }

        connectNodes(graph, nodes);

        return model;
    }

    private MutableGraph createGraph() {
        MutableGraph graph = mutGraph().setDirected(true);

        graph.graphAttrs().add(Rank.dir(Rank.RankDir.TOP_TO_BOTTOM));
        graph.nodeAttrs().add(Font.name("Arial"), Font.size(13));
        graph.nodeAttrs().add(Shape.CIRCLE, Style.FILLED, Color.rgb("475569"));
        graph.linkAttrs().add(Color.rgb("64748b"));

        return graph;
    }

    private MutableNode createNode(Operation operation, SystemConfig config) {
        String name = Operation.label(operation.id());
        String symbol = operation.type() == OperationType.FUNCTION
                ? operation.functionName() : operation.type().getSymbol();

        String weight = config.getDuration(operation.type()) + "[" + symbol + "]";
        String label = name + "\n" + weight;

        return mutNode(name).add(Label.of(label), Color.rgb(nodeColor(operation.type())).fill());
    }

    private void connectNodes(OperationGraph graph, Map<Integer, MutableNode> nodes) {
        for (Operation operation : graph.operations()) {
            MutableNode target = nodes.get(operation.id());

            for (int dependency : operation.dependencies()) {
                nodes.get(dependency).addLink(target);
            }
        }
    }

    private String nodeColor(OperationType type) {
        return switch (type) {
            case ADDITION -> "dbeafe";
            case SUBTRACTION -> "ffedd5";
            case MULTIPLICATION -> "dcfce7";
            case DIVISION -> "ede9fe";
            case FUNCTION -> "cffafe";
        };
    }
}