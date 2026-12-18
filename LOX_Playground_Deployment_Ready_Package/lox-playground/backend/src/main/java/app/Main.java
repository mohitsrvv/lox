package app;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Educational Java tree-walk interpreter demo.
 * Supported subset: numbers, strings, booleans, nil, variables, assignment,
 * arithmetic/comparison/equality, print, blocks, if/else, while, // comments.
 */
public class Main {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/run", Main::runEndpoint);
        server.createContext("/health", ex -> send(ex, 200, "{\"status\":\"ok\"}"));
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("LOX API listening on " + port);
    }

    private static void runEndpoint(HttpExchange ex) throws IOException {
        cors(ex);
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) { ex.sendResponseHeaders(204, -1); return; }
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { send(ex, 405, "{\"error\":\"POST required\"}"); return; }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String source = jsonString(body, "source");
        if (source == null) { send(ex, 400, "{\"error\":\"Missing source field\"}"); return; }
        if (source.length() > 20000) { send(ex, 413, "{\"error\":\"Source limit is 20,000 characters\"}"); return; }
        try {
            Interpreter interpreter = new Interpreter();
            String output = interpreter.run(source);
            send(ex, 200, "{\"output\":\"" + escapeJson(output) + "\",\"error\":null}");
        } catch (LoxError e) {
            send(ex, 200, "{\"output\":\"\",\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
        } catch (Exception e) {
            send(ex, 500, "{\"output\":\"\",\"error\":\"Internal interpreter error\"}");
        }
    }

    private static String jsonString(String body, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"", Pattern.DOTALL).matcher(body);
        if (!m.find()) return null;
        return m.group(1).replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t")
                .replace("\\\"", "\"").replace("\\\\", "\\");
    }
    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                .replace("\r", "\\r").replace("\t", "\\t");
    }
    private static void cors(HttpExchange ex) {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "POST, OPTIONS, GET");
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
    }
    private static void send(HttpExchange ex, int status, String body) throws IOException {
        cors(ex);
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    enum Type {
        LEFT_PAREN, RIGHT_PAREN, LEFT_BRACE, RIGHT_BRACE, COMMA, DOT, MINUS, PLUS,
        SEMICOLON, SLASH, STAR, BANG, BANG_EQUAL, EQUAL, EQUAL_EQUAL, GREATER,
        GREATER_EQUAL, LESS, LESS_EQUAL, IDENTIFIER, STRING, NUMBER,
        AND, ELSE, FALSE, IF, NIL, OR, PRINT, TRUE, VAR, WHILE, EOF
    }
    static final class Token {
        final Type type; final String lexeme; final Object literal; final int line;
        Token(Type type, String lexeme, Object literal, int line) {
            this.type=type; this.lexeme=lexeme; this.literal=literal; this.line=line;
        }
        public String toString() { return type + " " + lexeme + " " + literal; }
    }
    static final class LoxError extends RuntimeException {
        LoxError(String message) { super(message); }
    }
    static final class Scanner {
        private final String source; private final List<Token> tokens=new ArrayList<>();
        private int start=0, current=0, line=1;
        private static final Map<String,Type> KEYWORDS=Map.ofEntries(
            Map.entry("and",Type.AND),Map.entry("else",Type.ELSE),Map.entry("false",Type.FALSE),
            Map.entry("if",Type.IF),Map.entry("nil",Type.NIL),Map.entry("or",Type.OR),
            Map.entry("print",Type.PRINT),Map.entry("true",Type.TRUE),Map.entry("var",Type.VAR),
            Map.entry("while",Type.WHILE));
        Scanner(String source) { this.source=source; }
        List<Token> scan() {
            while (!end()) { start=current; scanToken(); }
            tokens.add(new Token(Type.EOF,"",null,line)); return tokens;
        }
        private void scanToken() {
            char c=advance();
            switch(c) {
                case '(': add(Type.LEFT_PAREN); break; case ')': add(Type.RIGHT_PAREN); break;
                case '{': add(Type.LEFT_BRACE); break; case '}': add(Type.RIGHT_BRACE); break;
                case ',': add(Type.COMMA); break; case '.': add(Type.DOT); break;
                case '-': add(Type.MINUS); break; case '+': add(Type.PLUS); break;
                case ';': add(Type.SEMICOLON); break; case '*': add(Type.STAR); break;
                case '!': add(match('=')?Type.BANG_EQUAL:Type.BANG); break;
                case '=': add(match('=')?Type.EQUAL_EQUAL:Type.EQUAL); break;
                case '<': add(match('=')?Type.LESS_EQUAL:Type.LESS); break;
                case '>': add(match('=')?Type.GREATER_EQUAL:Type.GREATER); break;
                case '/': if(match('/')) while(peek()!='\n'&&!end()) advance(); else add(Type.SLASH); break;
                case ' ': case '\r': case '\t': break;
                case '\n': line++; break;
                case '"': string(); break;
                default:
                    if (digit(c)) number();
                    else if (alpha(c)) identifier();
                    else throw error("Unexpected character '" + c + "' at line " + line + ".");
            }
        }
        private void string() {
            while(peek()!='"'&&!end()) { if(peek()=='\n') line++; advance(); }
            if(end()) throw error("Unterminated string at line " + line + ".");
            advance(); add(Type.STRING,source.substring(start+1,current-1));
        }
        private void number() {
            while(digit(peek())) advance();
            if(peek()=='.'&&digit(peekNext())) { advance(); while(digit(peek())) advance(); }
            add(Type.NUMBER,Double.parseDouble(source.substring(start,current)));
        }
        private void identifier() {
            while(alphaNumeric(peek())) advance();
            String text=source.substring(start,current);
            add(KEYWORDS.getOrDefault(text,Type.IDENTIFIER));
        }
        private boolean end(){return current>=source.length();}
        private char advance(){return source.charAt(current++);}
        private void add(Type t){add(t,null);}
        private void add(Type t,Object literal){tokens.add(new Token(t,source.substring(start,current),literal,line));}
        private boolean match(char c){if(end()||source.charAt(current)!=c)return false;current++;return true;}
        private char peek(){return end()?'\0':source.charAt(current);}
        private char peekNext(){return current+1>=source.length()?'\0':source.charAt(current+1);}
        private boolean digit(char c){return c>='0'&&c<='9';}
        private boolean alpha(char c){return (c>='a'&&c<='z')||(c>='A'&&c<='Z')||c=='_';}
        private boolean alphaNumeric(char c){return alpha(c)||digit(c);}
        private LoxError error(String m){return new LoxError(m);}
    }

    interface Expr {}
    record Literal(Object value) implements Expr {}
    record Grouping(Expr expression) implements Expr {}
    record Unary(Token operator, Expr right) implements Expr {}
    record Binary(Expr left, Token operator, Expr right) implements Expr {}
    record Variable(Token name) implements Expr {}
    record Assign(Token name, Expr value) implements Expr {}
    record Logical(Expr left, Token operator, Expr right) implements Expr {}

    interface Stmt {}
    record ExpressionStmt(Expr expression) implements Stmt {}
    record PrintStmt(Expr expression) implements Stmt {}
    record VarStmt(Token name, Expr initializer) implements Stmt {}
    record BlockStmt(List<Stmt> statements) implements Stmt {}
    record IfStmt(Expr condition, Stmt thenBranch, Stmt elseBranch) implements Stmt {}
    record WhileStmt(Expr condition, Stmt body) implements Stmt {}

    static final class Parser {
        private final List<Token> tokens; private int current=0;
        Parser(List<Token> tokens){this.tokens=tokens;}
        List<Stmt> parse(){List<Stmt> s=new ArrayList<>();while(!check(Type.EOF))s.add(declaration());return s;}
        private Stmt declaration(){if(match(Type.VAR))return varDeclaration();return statement();}
        private Stmt varDeclaration(){
            Token name=consume(Type.IDENTIFIER,"Expect variable name.");
            Expr init=match(Type.EQUAL)?expression():new Literal(null);
            consume(Type.SEMICOLON,"Expect ';' after variable declaration.");
            return new VarStmt(name,init);
        }
        private Stmt statement(){
            if(match(Type.PRINT)){Expr v=expression();consume(Type.SEMICOLON,"Expect ';' after value.");return new PrintStmt(v);}
            if(match(Type.LEFT_BRACE))return new BlockStmt(block());
            if(match(Type.IF)){
                consume(Type.LEFT_PAREN,"Expect '(' after if.");Expr c=expression();
                consume(Type.RIGHT_PAREN,"Expect ')' after condition.");Stmt then=statement();
                Stmt other=match(Type.ELSE)?statement():null;return new IfStmt(c,then,other);
            }
            if(match(Type.WHILE)){
                consume(Type.LEFT_PAREN,"Expect '(' after while.");Expr c=expression();
                consume(Type.RIGHT_PAREN,"Expect ')' after condition.");return new WhileStmt(c,statement());
            }
            Expr e=expression();consume(Type.SEMICOLON,"Expect ';' after expression.");return new ExpressionStmt(e);
        }
        private List<Stmt> block(){List<Stmt>s=new ArrayList<>();while(!check(Type.RIGHT_BRACE)&&!check(Type.EOF))s.add(declaration());consume(Type.RIGHT_BRACE,"Expect '}' after block.");return s;}
        private Expr expression(){return assignment();}
        private Expr assignment(){
            Expr e=or();
            if(match(Type.EQUAL)){Token equals=previous();Expr value=assignment();if(e instanceof Variable v)return new Assign(v.name(),value);throw error(equals,"Invalid assignment target.");}
            return e;
        }
        private Expr or(){Expr e=and();while(match(Type.OR)){Token op=previous();e=new Logical(e,op,and());}return e;}
        private Expr and(){Expr e=equality();while(match(Type.AND)){Token op=previous();e=new Logical(e,op,equality());}return e;}
        private Expr equality(){Expr e=comparison();while(match(Type.BANG_EQUAL,Type.EQUAL_EQUAL)){Token op=previous();e=new Binary(e,op,comparison());}return e;}
        private Expr comparison(){Expr e=term();while(match(Type.GREATER,Type.GREATER_EQUAL,Type.LESS,Type.LESS_EQUAL)){Token op=previous();e=new Binary(e,op,term());}return e;}
        private Expr term(){Expr e=factor();while(match(Type.MINUS,Type.PLUS)){Token op=previous();e=new Binary(e,op,factor());}return e;}
        private Expr factor(){Expr e=unary();while(match(Type.SLASH,Type.STAR)){Token op=previous();e=new Binary(e,op,unary());}return e;}
        private Expr unary(){if(match(Type.BANG,Type.MINUS)){Token op=previous();return new Unary(op,unary());}return primary();}
        private Expr primary(){
            if(match(Type.FALSE))return new Literal(false);if(match(Type.TRUE))return new Literal(true);if(match(Type.NIL))return new Literal(null);
            if(match(Type.NUMBER,Type.STRING))return new Literal(previous().literal);
            if(match(Type.IDENTIFIER))return new Variable(previous());
            if(match(Type.LEFT_PAREN)){Expr e=expression();consume(Type.RIGHT_PAREN,"Expect ')' after expression.");return new Grouping(e);}
            throw error(peek(),"Expect expression.");
        }
        private boolean match(Type... types){for(Type t:types)if(check(t)){advance();return true;}return false;}
        private Token consume(Type t,String m){if(check(t))return advance();throw error(peek(),m);}
        private boolean check(Type t){return peek().type==t;}
        private Token advance(){if(!check(Type.EOF))current++;return previous();}
        private boolean isAtEnd(){return check(Type.EOF);}
        private Token peek(){return tokens.get(current);}
        private Token previous(){return tokens.get(current-1);}
        private LoxError error(Token t,String m){return new LoxError("[line "+t.line+"] "+m);}
    }

    static final class Environment {
        final Environment enclosing; final Map<String,Object> values=new HashMap<>();
        Environment(){this(null);} Environment(Environment enclosing){this.enclosing=enclosing;}
        void define(String n,Object v){values.put(n,v);}
        Object get(Token n){if(values.containsKey(n.lexeme))return values.get(n.lexeme);if(enclosing!=null)return enclosing.get(n);throw new LoxError("[line "+n.line+"] Undefined variable '"+n.lexeme+"'.");}
        void assign(Token n,Object v){if(values.containsKey(n.lexeme)){values.put(n.lexeme,v);return;}if(enclosing!=null){enclosing.assign(n,v);return;}throw new LoxError("[line "+n.line+"] Undefined variable '"+n.lexeme+"'.");}
    }
    static final class Interpreter {
        private Environment environment=new Environment(); private final StringBuilder output=new StringBuilder();
        String run(String source){
            List<Token> tokens=new Scanner(source).scan();
            List<Stmt> statements=new Parser(tokens).parse();
            for(Stmt s:statements)execute(s);
            return output.toString();
        }
        private void execute(Stmt s){
            if(s instanceof ExpressionStmt x){evaluate(x.expression());}
            else if(s instanceof PrintStmt x){output.append(stringify(evaluate(x.expression()))).append('\n');}
            else if(s instanceof VarStmt x){environment.define(x.name().lexeme,evaluate(x.initializer()));}
            else if(s instanceof BlockStmt x){Environment previous=environment;try{environment=new Environment(previous);for(Stmt st:x.statements())execute(st);}finally{environment=previous;}}
            else if(s instanceof IfStmt x){if(truthy(evaluate(x.condition())))execute(x.thenBranch());else if(x.elseBranch()!=null)execute(x.elseBranch());}
            else if(s instanceof WhileStmt x){int guard=0;while(truthy(evaluate(x.condition()))){if(++guard>10000)throw new LoxError("Loop stopped after 10,000 iterations (demo safety limit).");execute(x.body());}}
        }
        private Object evaluate(Expr e){
            if(e instanceof Literal x)return x.value();
            if(e instanceof Grouping x)return evaluate(x.expression());
            if(e instanceof Variable x)return environment.get(x.name());
            if(e instanceof Assign x){Object v=evaluate(x.value());environment.assign(x.name(),v);return v;}
            if(e instanceof Unary x){Object r=evaluate(x.right());return switch(x.operator().type){case MINUS->-number(r,x.operator());case BANG->!truthy(r);default->null;};}
            if(e instanceof Logical x){Object l=evaluate(x.left());if(x.operator().type==Type.OR){if(truthy(l))return l;}else if(!truthy(l))return l;return evaluate(x.right());}
            if(e instanceof Binary x){
                Object l=evaluate(x.left()),r=evaluate(x.right());
                return switch(x.operator().type){
                    case PLUS -> plus(l,r,x.operator());
                    case MINUS -> number(l,x.operator())-number(r,x.operator());
                    case STAR -> number(l,x.operator())*number(r,x.operator());
                    case SLASH -> {double d=number(r,x.operator());if(d==0)throw new LoxError("Division by zero.");yield number(l,x.operator())/d;}
                    case GREATER -> number(l,x.operator())>number(r,x.operator());
                    case GREATER_EQUAL -> number(l,x.operator())>=number(r,x.operator());
                    case LESS -> number(l,x.operator())<number(r,x.operator());
                    case LESS_EQUAL -> number(l,x.operator())<=number(r,x.operator());
                    case EQUAL_EQUAL -> Objects.equals(l,r);
                    case BANG_EQUAL -> !Objects.equals(l,r);
                    default -> null;
                };
            }
            return null;
        }
        private Object plus(Object a,Object b,Token t){if(a instanceof Double x&&b instanceof Double y)return x+y;if(a instanceof String x&&b instanceof String y)return x+y;throw new LoxError("[line "+t.line+"] '+' expects two numbers or two strings.");}
        private double number(Object o,Token t){if(o instanceof Double d)return d;throw new LoxError("[line "+t.line+"] Operand must be a number.");}
        private boolean truthy(Object o){return !(o==null||Boolean.FALSE.equals(o));}
        private String stringify(Object o){if(o==null)return "nil";if(o instanceof Double d){if(d==Math.rint(d))return Long.toString(d.longValue());}return o.toString();}
    }
}
