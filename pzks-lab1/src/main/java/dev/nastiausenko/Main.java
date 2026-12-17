package dev.nastiausenko;

import dev.nastiausenko.console.ConsoleStyle;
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
import dev.nastiausenko.lab5.graph.OperationGraph;
import dev.nastiausenko.lab5.scheduler.BasicOperationScheduler;
import dev.nastiausenko.lab5.scheduler.OperationScheduler;
import dev.nastiausenko.lab5.simulation.SimulationResult;
import dev.nastiausenko.lab6.FormEvaluation;
import dev.nastiausenko.lab6.FormSearchResult;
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
    private final ConsoleStyle consoleStyle = new ConsoleStyle();

    private final ExpressionTreePrinter treePrinter = new ExpressionTreePrinter();
    private final OperationGraphPrinter graphPrinter = new OperationGraphPrinter();
    private final GanttChartPrinter ganttPrinter = new GanttChartPrinter();
    private final PerformanceMetricsPrinter metricsPrinter = new PerformanceMetricsPrinter();
    private final SystemConfigConsole configConsole = new SystemConfigConsole(System.out);

    private final OperationScheduler basicScheduler = new BasicOperationScheduler();
    private final Lab6Runner lab6Runner = new Lab6Runner();

    private SystemConfig systemConfig = new SystemConfig();
    private SearchMode searchMode = SearchMode.COMPARE;

    private enum SearchMode { EXHAUSTIVE, DIRECTED, COMPARE }

    public static void main(String[] args) {
        new Main().run();
    }

    private void run() {
        System.out.println(consoleStyle.apply("ЛР-5 і ЛР-6: варіант 84", ConsoleStyle.HEADING));
        configConsole.printHelp();
        printSearchHelp();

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
            case ":help" -> {
                configConsole.printHelp();
                printSearchHelp();
            }
            case ":search" -> printSearchHelp();
            default -> {
                if (command.matches(":search\\s+.*")) {
                    configureSearch(command);
                } else if (command.matches(":config\\s+.*")) {
                    configConsole.edit(command, systemConfig);
                } else {
                    System.out.println("Невідома команда. Введіть :help для перегляду команд.");
                }
            }
        }
    }

    private void configureSearch(String command) {
        SearchMode selected = switch (command.strip().replaceAll("\\s+", " ")) {
            case ":search exhaustive" -> SearchMode.EXHAUSTIVE;
            case ":search directed" -> SearchMode.DIRECTED;
            case ":search compare" -> SearchMode.COMPARE;
            default -> null;
        };
        if (selected == null) {
            System.out.println("Режими пошуку: :search exhaustive, :search directed, :search compare.");
            return;
        }
        searchMode = selected;
        System.out.println("Режим ЛР-6: " + searchMode.name().toLowerCase(java.util.Locale.ROOT));
    }

    private void printSearchHelp() {
        System.out.println("\nЛР-6: :search exhaustive – перебір; :search directed – направлений пошук;");
        System.out.println(":search compare – порівняння обох способів (поточний режим: "
                + searchMode.name().toLowerCase(java.util.Locale.ROOT) + ").");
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
            treePrinter.print("Дерево вхідного виразу", root, System.out);

            ExpressionNode parallel = runLab2(root);
            FormSearchResult result;
            if (searchMode == SearchMode.DIRECTED) {
                result = lab6Runner.runDirected(parallel, systemConfig, System.out).searchResult();
            } else {
                CommutativeTransformer.Result lab3Result = runLab3(parallel);
                DistributiveTransformer.Result lab4Result = runLab4(parallel);
                result = searchMode == SearchMode.EXHAUSTIVE
                        ? lab6Runner.run(parallel, lab3Result, lab4Result, systemConfig, System.out)
                        : lab6Runner.compare(parallel, lab3Result, lab4Result, systemConfig, System.out).selectedResult();
            }

            printBestForm(result);
        } catch (ArithmeticException exception) {
            printError("Помилка обчислення: " + exception.getMessage());
        } catch (IllegalArgumentException exception) {
            printError("Помилка обробки виразу: " + exception.getMessage());
        }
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

    private void printBestForm(FormSearchResult result) {
        if (result.bestForms().isEmpty()) {
            return;
        }

        FormEvaluation best = result.bestForms().get(0);

        consoleStyle.heading("Найкраща знайдена форма (" + best.form().label() + ")", System.out);
        System.out.println("Вираз: " + best.form().expression());
        System.out.println();

        treePrinter.renderLines(best.form().root(), consoleStyle.useColor())
                .forEach(System.out::println);

        printSchedule(best);

        saveGraph(best.graph());
    }

    private void printSchedule(FormEvaluation evaluation) {
        OperationGraph graph = evaluation.graph();
        SimulationResult criticalPathResult = evaluation.simulationResult();

        try {
            SimulationResult basicResult = basicScheduler.schedule(graph, systemConfig);

            metricsPrinter.printScheduleComparison(
                    graphPrinter.tableLines(graph),
                    basicResult.totalTime(),
                    criticalPathResult.totalTime(),
                    "розклад за критичним шляхом",
                    System.out);
        } catch (IllegalArgumentException exception) {
            graphPrinter.printTable(graph, System.out);
            printError("Не вдалося побудувати базовий розклад: " + exception.getMessage());
        }

        ganttPrinter.print(criticalPathResult, System.out);
        metricsPrinter.print(evaluation.metrics(), System.out);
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

    private void printError(String message) {
        System.out.println("\n" + consoleStyle.apply(message, ConsoleStyle.ERROR));
    }

    private void printErrors(String expression, List<LexicalError> lexicalErrors, List<SyntaxError> syntaxErrors) {
        Set<Integer> positions = new HashSet<>();

        lexicalErrors.forEach(error -> positions.add(error.position()));
        syntaxErrors.forEach(error -> positions.add(error.getPosition()));

        System.out.println("\n" + consoleStyle.apply("Помилки:", ConsoleStyle.ERROR));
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
