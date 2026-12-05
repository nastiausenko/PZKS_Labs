package dev.nastiausenko;

import dev.nastiausenko.expression.ExpressionNode;
import dev.nastiausenko.expression.ExpressionParser;
import dev.nastiausenko.expression.ExpressionTreePrinter;
import dev.nastiausenko.lab1.lexer.Lexer;
import dev.nastiausenko.lab1.lexer.LexicalError;
import dev.nastiausenko.lab1.lexer.Token;
import dev.nastiausenko.lab1.syntax.SyntaxAnalyzer;
import dev.nastiausenko.lab1.syntax.SyntaxError;
import dev.nastiausenko.lab2.ExpressionOptimizer;
import dev.nastiausenko.lab2.ParallelTreeBuilder;
import dev.nastiausenko.lab3.CommutativeTransformer;
import dev.nastiausenko.lab4.DistributiveTransformer;
import dev.nastiausenko.lab5.config.SystemConfig;
import dev.nastiausenko.lab5.console.SystemConfigConsole;
import dev.nastiausenko.lab5.console.printer.GanttChartPrinter;
import dev.nastiausenko.lab5.console.printer.OperationGraphPrinter;
import dev.nastiausenko.lab5.console.printer.PerformanceMetricsPrinter;
import dev.nastiausenko.lab5.console.printer.PerformanceMetricsPrinter.FormSimulation;
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.graph.OperationGraphBuilder;
import dev.nastiausenko.lab5.scheduler.BasicOperationScheduler;
import dev.nastiausenko.lab5.scheduler.CriticalPathScheduler;
import dev.nastiausenko.lab5.scheduler.OperationScheduler;
import dev.nastiausenko.lab5.simulation.PerformanceMetrics;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab6.Lab6Runner;
import guru.nidi.graphviz.engine.GraphvizException;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

public class Main {
    private static final Path GRAPH_OUTPUT = Path.of("build", "lab5");
    private static final String MODULE_NAME = "pzks-lab1";

    private final Lexer lexer = new Lexer();
    private final SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();

    private final ExpressionTreePrinter treePrinter = new ExpressionTreePrinter();
    private final OperationGraphPrinter graphPrinter = new OperationGraphPrinter();
    private final GanttChartPrinter ganttPrinter = new GanttChartPrinter();
    private final PerformanceMetricsPrinter metricsPrinter = new PerformanceMetricsPrinter();
    private final SystemConfigConsole configConsole = new SystemConfigConsole(System.out);

    private final OperationGraphBuilder graphBuilder = new OperationGraphBuilder();
    private final OperationScheduler basicScheduler = new BasicOperationScheduler();
    private final OperationScheduler criticalPathScheduler = new CriticalPathScheduler();
    private final Lab6Runner lab6Runner = new Lab6Runner();

    private SystemConfig systemConfig = new SystemConfig();

    public static void main(String[] args) {
        new Main().run();
    }

    private void run() {
        System.out.println("ЛР-5 і ЛР-6: варіант 84");
        configConsole.printHelp();

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("> ");

                if (!scanner.hasNextLine()) {
                    break;
                }

                String input = scanner.nextLine();
                String command = input.trim();

                if (command.equals("exit")) {
                    break;
                }

                if (command.startsWith(":")) {
                    processCommand(command, scanner);
                } else if (!input.isBlank()) {
                    processExpression(input);
                }
            }
        }
    }

    private void processCommand(String command, Scanner scanner) {
        switch (command) {
            case ":config" -> systemConfig = configConsole.configure(scanner, systemConfig);
            case ":system" -> configConsole.printConfig(systemConfig);
            case ":reset" -> resetConfig();
            case ":help" -> configConsole.printHelp();
            default -> {
                if (command.matches(":config\\s+.*")) {
                    configConsole.edit(command, systemConfig);
                } else {
                    System.out.println("Невідома команда. Введіть :help для перегляду команд.");
                }
            }
        }
    }

    private void resetConfig() {
        systemConfig = new SystemConfig();
        System.out.println("Відновлено конфігурацію варіанта 84.");
        configConsole.printConfig(systemConfig);
    }

    private void processExpression(String input) {
        List<Token> tokens = runLab1(input);

        if (tokens == null) {
            return;
        }

        try {
            ExpressionNode root = new ExpressionParser(tokens).parse();
            ExpressionNode parallel = runLab2(root);
            CommutativeTransformer.Result lab3Result = runLab3(parallel);
            DistributiveTransformer.Result lab4Result = runLab4(parallel);

            ExpressionNode balanced = lab3Result.balancedRoot();
            ExpressionNode distributive = lab4Result.bestForm().root();

            printExpressionTrees(parallel, balanced, distributive);
            runLab5(parallel, balanced, distributive);
            lab6Runner.run(parallel, lab3Result, lab4Result, systemConfig, System.out);
        } catch (ArithmeticException exception) {
            System.out.println("\nПомилка обчислення: " + exception.getMessage());
        }
    }

    private void printExpressionTrees(ExpressionNode parallel, ExpressionNode balanced, ExpressionNode distributive) {
        List<String> titles = List.of("Паралельна форма ЛР-2", "Збалансоване дерево ЛР-3", "Обрана форма ЛР-4");
        treePrinter.printSideBySide(titles, List.of(parallel, balanced, distributive));
    }

    private List<Token> runLab1(String input) {
        List<Token> tokens = lexer.tokenize(input);
        List<LexicalError> lexicalErrors = lexer.getErrors();
        List<SyntaxError> syntaxErrors = syntaxAnalyzer.analyze(tokens);

        if (!lexicalErrors.isEmpty() || !syntaxErrors.isEmpty()) {
            printErrors(input, lexicalErrors, syntaxErrors);
            return null;
        }

        return tokens;
    }

    private ExpressionNode runLab2(ExpressionNode root) {
        ExpressionNode optimized = new ExpressionOptimizer().optimize(root.copy());
        return new ParallelTreeBuilder().build(optimized.copy());
    }

    private CommutativeTransformer.Result runLab3(ExpressionNode input) {
        return new CommutativeTransformer().transform(input);
    }

    private DistributiveTransformer.Result runLab4(ExpressionNode input) {
        return new DistributiveTransformer().transform(input);
    }

    private void runLab5(ExpressionNode parallel, ExpressionNode balanced, ExpressionNode distributive) {
        try {
            OperationGraph graph = graphBuilder.build(parallel);

            FormSimulation lab2 = simulateForm("ЛР-2", graph);

            if (lab2.result() != null) {
                printSchedule(graph, lab2.result());
            } else {
                graphPrinter.printTable(graph, System.out);
            }

            FormSimulation lab3 = simulateForm("ЛР-3", graphBuilder.build(balanced));
            FormSimulation lab4 = simulateForm("ЛР-4", graphBuilder.build(distributive));

            metricsPrinter.printFormComparison(List.of(lab2, lab3, lab4), systemConfig, System.out);
            saveGraph(graph);
        } catch (IllegalArgumentException exception) {
            System.out.println("Не вдалося побудувати або змоделювати граф операцій: " + exception.getMessage());
        }
    }

    private FormSimulation simulateForm(String lab, OperationGraph graph) {
        try {
            SimulationResult result = criticalPathScheduler.schedule(graph, systemConfig);
            return new FormSimulation(lab, graph, result, null);
        } catch (IllegalArgumentException exception) {
            return new FormSimulation(lab, graph, null, exception.getMessage());
        }
    }

    private void printSchedule(OperationGraph graph, SimulationResult criticalPathResult) {
        SimulationResult basicResult = basicScheduler.schedule(graph, systemConfig);

        boolean criticalPathFaster = criticalPathResult.totalTime() < basicResult.totalTime();
        SimulationResult selectedResult = criticalPathFaster ? criticalPathResult : basicResult;
        String selectedScheduler = criticalPathFaster ? "розклад за критичним шляхом" : "базовий розклад";

        metricsPrinter.printScheduleComparison(graphPrinter.tableLines(graph), basicResult.totalTime(),
                criticalPathResult.totalTime(), selectedScheduler, System.out);

        ganttPrinter.print(selectedResult, System.out);
        metricsPrinter.print(PerformanceMetrics.calculate(graph, selectedResult), System.out);
    }

    private void saveGraph(OperationGraph graph) {
        try {
            Path svg = graphPrinter.save(graph, systemConfig, graphOutputDirectory());
            System.out.println("\nГраф залежностей збережено: " + svg.toAbsolutePath());
        } catch (IOException | GraphvizException exception) {
            System.out.println("Не вдалося зберегти SVG графа: " + exception.getMessage());
            System.out.println("Для візуалізації потрібна команда Graphviz dot у PATH.");
        }
    }

    private Path graphOutputDirectory() throws IOException {
        var source = Main.class.getProtectionDomain().getCodeSource();

        if (source != null && "file".equals(source.getLocation().getProtocol())) {
            Path location;

            try {
                location = Path.of(source.getLocation().toURI());
            } catch (URISyntaxException exception) {
                throw new IOException("Не вдалося визначити шлях до модуля " + MODULE_NAME, exception);
            }

            for (Path directory = location; directory != null; directory = directory.getParent()) {
                if (isGradleProject(directory)) {
                    return directory.resolve(GRAPH_OUTPUT);
                }
            }
        }

        Path module = Path.of(MODULE_NAME);
        return isGradleProject(module) ? module.resolve(GRAPH_OUTPUT) : GRAPH_OUTPUT;
    }

    private boolean isGradleProject(Path directory) {
        return Files.isRegularFile(directory.resolve("settings.gradle"))
                && Files.isRegularFile(directory.resolve("build.gradle"));
    }

    private void printErrors(String expression, List<LexicalError> lexicalErrors, List<SyntaxError> syntaxErrors) {
        Set<Integer> positions = new HashSet<>();

        lexicalErrors.forEach(error -> positions.add(error.position()));
        syntaxErrors.forEach(error -> positions.add(error.getPosition()));

        System.out.println("\nПомилки:");
        System.out.println(expression);

        for (int i = 0; i <= expression.length(); i++) {
            System.out.print(positions.contains(i) ? '^' : ' ');
        }

        System.out.println();

        int number = 1;

        for (LexicalError error : lexicalErrors) {
            System.out.printf("%d. Лексична помилка, позиція %d: %s%n", number++, error.position(), error.error());
        }

        for (SyntaxError error : syntaxErrors) {
            System.out.printf("%d. Синтаксична помилка, позиція %d: %s%n", number++, error.getPosition(), error.getError());
        }
    }
}
