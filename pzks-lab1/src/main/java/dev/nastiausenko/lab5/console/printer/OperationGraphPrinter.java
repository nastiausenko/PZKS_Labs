package dev.nastiausenko.lab5.console.printer;

import dev.nastiausenko.lab5.graph.Operation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.graph.OperationType;
import dev.nastiausenko.lab5.config.SystemConfig;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static guru.nidi.graphviz.model.Factory.mutGraph;
import static guru.nidi.graphviz.model.Factory.mutNode;

public class OperationGraphPrinter {
    public void printTable(OperationGraph graph, PrintStream out) {
        if (graph.operations().isEmpty()) {
            out.println("\nПісля оптимізації операцій немає.");
            return;
        }

        String operationHeader = "Операція";
        String dependencyHeader = "Залежності";
        List<Operation> operations = graph.operations();
        int idWidth = operations.stream().mapToInt(operation -> Operation.label(operation.id()).length())
                .max().orElse(2);
        int operationWidth = operations.stream().mapToInt(operation -> operation.expression().length())
                .max().orElse(0);
        operationWidth = Math.max(operationHeader.length(), operationWidth);
        String rowFormat = "%-" + idWidth + "s | %-" + operationWidth + "s | %s%n";

        out.println();
        out.printf(rowFormat, "ID", operationHeader, dependencyHeader);
        out.println("-".repeat(idWidth) + "-+-" + "-".repeat(operationWidth) + "-+-"
                + "-".repeat(dependencyHeader.length()));
        for (Operation operation : operations) {
            String dependencies = operation.dependencies().stream().map(Operation::label)
                    .collect(Collectors.joining(", "));
            out.printf(rowFormat, Operation.label(operation.id()), operation.expression(),
                    dependencies.isEmpty() ? "—" : dependencies);
        }
    }

    public Path save(OperationGraph graph, SystemConfig config, Path directory) throws IOException {
        Files.createDirectories(directory);
        Path svg = directory.resolve("operation-graph-compact.svg");
        MutableGraph model = toGraphviz(graph, config);

        try (var engine = new GraphvizCmdLineEngine()) {
            Graphviz.useEngine(engine.timeout(20, TimeUnit.SECONDS));
            Graphviz.fromGraph(model).render(Format.SVG).toFile(svg.toFile());
        } finally {
            Graphviz.releaseEngine();
        }
        return svg;
    }

    private MutableGraph toGraphviz(OperationGraph graph, SystemConfig config) {
        MutableGraph model = mutGraph().setDirected(true);
        model.graphAttrs().add(Rank.dir(Rank.RankDir.TOP_TO_BOTTOM));
        var nodeAttributes = model.nodeAttrs();
        nodeAttributes.add(Font.name("Arial"), Font.size(13));
        nodeAttributes.add(Shape.CIRCLE, Style.FILLED, Color.rgb("475569"));
        model.linkAttrs().add(Color.rgb("64748b"));

        Map<Integer, MutableNode> nodes = new LinkedHashMap<>();
        for (Operation operation : graph.operations()) {
            String name = Operation.label(operation.id());
            String symbol = operation.type() == OperationType.FUNCTION ? operation.functionName() : operation.type().getSymbol();
            String weight = config.getDuration(operation.type()) + "[" + symbol + "]";
            MutableNode node = mutNode(name).add(Label.of(name + "\n" + weight),
                    Color.rgb(color(operation.type())).fill());
            nodes.put(operation.id(), node);
            model.add(node);
            for (int dependency : operation.dependencies()) {
                nodes.get(dependency).addLink(node);
            }
        }
        return model;
    }

    private String color(OperationType type) {
        return switch (type) {
            case ADDITION -> "dbeafe";
            case SUBTRACTION -> "ffedd5";
            case MULTIPLICATION -> "dcfce7";
            case DIVISION -> "ede9fe";
            case FUNCTION -> "cffafe";
        };
    }
}
