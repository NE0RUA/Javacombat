package com.javacombat.app.engine

import com.javacombat.app.model.ArenaLevel

/**
 * Lightweight 100% offline Java-subset lexer, recursive-descent parser, and tree-walking
 * interpreter built specifically for JavaCombat's 11 2D Arena levels.
 *
 * Supports: classes, inheritance (extends/implements), polymorphism, super/this, private access
 * diagnostics, ArrayList<T>, 1D/2D arrays + .length, for/while/do-while, if/else-if/else,
 * break/continue/return, compound assignments, inc/dec, string concatenation, System.out.println,
 * and all Hero/Companion methods.
 */
object ArenaJavaInterpreter {
    private const val MAX_EVAL_STEPS = 5000

    fun execute(level: ArenaLevel, source: String): ArenaExecutionResult {
        val world = ArenaWorld(level)
        val studentLines = countMeaningfulLines(source)

        val preError = runBeginnerPreChecks(source)
        if (preError != null) {
            world.emit("error", world.heroX, world.heroY, preError)
            return world.toResult(level, studentLines, preError, JavaErrorTranslator.translate(preError))
        }

        return try {
            val tokens = Lexer(source).tokenize()
            val parser = Parser(tokens, source)
            val program = parser.parseProgram()
            val interpreter = Interpreter(world, program)
            interpreter.runEntryPoint()
            world.toResult(level, studentLines)
        } catch (e: ArenaCompileException) {
            val msg = e.message ?: "HeroAction.java:1: error: syntax error"
            world.emit("error", world.heroX, world.heroY, msg)
            world.toResult(level, studentLines, msg, JavaErrorTranslator.translate(msg))
        } catch (e: ArenaRuntimeException) {
            val msg = e.message ?: "RuntimeException"
            world.emit("error", world.heroX, world.heroY, msg)
            world.toResult(level, studentLines, msg, JavaErrorTranslator.translate(msg))
        } catch (e: Exception) {
            val msg = "${e.javaClass.simpleName}: ${e.message ?: "执行错误"}"
            world.emit("error", world.heroX, world.heroY, msg)
            world.toResult(level, studentLines, msg, JavaErrorTranslator.translate(msg))
        }
    }

    private fun countMeaningfulLines(code: String): Int {
        return code.lines().count { raw ->
            val t = raw.trim()
            t.isNotEmpty() && !t.startsWith("//") && !t.startsWith("/*") && !t.startsWith("*") && !t.startsWith("import ")
        }
    }

    private fun runBeginnerPreChecks(source: String): String? {
        val lines = source.lines()
        val declaredClasses = Regex("""\b(?:class|interface)\s+([A-Za-z_]\w*)""").findAll(source)
            .map { it.groupValues[1] }.toSet()

        var inBlockComment = false
        for ((idx, line) in lines.withIndex()) {
            val lineNo = idx + 1
            var i = 0
            var inStr = false
            var inChar = false
            val codeOnly = StringBuilder()

            while (i < line.length) {
                val c = line[i]
                val next = if (i + 1 < line.length) line[i + 1] else '\u0000'
                if (inBlockComment) {
                    if (c == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                    } else {
                        i++
                    }
                    continue
                }
                if (!inStr && !inChar && c == '/' && next == '/') break
                if (!inStr && !inChar && c == '/' && next == '*') {
                    inBlockComment = true
                    i += 2
                    continue
                }
                if (inStr) {
                    if (c == '\\' && i + 1 < line.length) {
                        i += 2
                        continue
                    }
                    if (c == '"') inStr = false
                    i++
                    continue
                }
                if (inChar) {
                    if (c == '\\' && i + 1 < line.length) {
                        i += 2
                        continue
                    }
                    if (c == '\'') inChar = false
                    i++
                    continue
                }

                when (c) {
                    '；' -> return "HeroAction.java:$lineNo: error: illegal character: '\\uff1b'"
                    '（' -> return "HeroAction.java:$lineNo: error: illegal character: '\\uff08'"
                    '）' -> return "HeroAction.java:$lineNo: error: illegal character: '\\uff09'"
                    '“' -> return "HeroAction.java:$lineNo: error: illegal character: '\\u201c'"
                    '”' -> return "HeroAction.java:$lineNo: error: illegal character: '\\u201d'"
                    '"' -> inStr = true
                    '\'' -> {
                        val endQuote = line.indexOf('\'', i + 1)
                        if (endQuote > i + 2 && line[i + 1] != '\\') {
                            return "HeroAction.java:$lineNo: error: unclosed character literal"
                        }
                        inChar = true
                    }
                    else -> codeOnly.append(c)
                }
                i++
            }
            if (inStr) {
                return "HeroAction.java:$lineNo: error: unclosed string literal"
            }
            val cleaned = codeOnly.toString()
            if (cleaned.contains("system.out")) {
                return "HeroAction.java:$lineNo: error: package system does not exist"
            }
            if (Regex("""\bextends\s+\w+\s*,\s*\w+""").containsMatchIn(cleaned)) {
                return "HeroAction.java:$lineNo: error: incompatible types: Java 只支持单继承，不能同时 extends 多个类"
            }
            if (Regex("""\bnew\s+(?:Companion|Elemental)\s*\(""").containsMatchIn(cleaned)) {
                return "HeroAction.java:$lineNo: error: Companion/Elemental is abstract; cannot be instantiated"
            }
            if (Regex("""\.\s*length\s*\(\s*\)""").containsMatchIn(cleaned) &&
                Regex("""\b(counts|energy|team|arr)\s*\.\s*length\s*\(\s*\)""").containsMatchIn(cleaned)
            ) {
                return "HeroAction.java:$lineNo: error: cannot find symbol method length() on array"
            }
            if (Regex("""\bif\s*\([^=<>!]*[^=<>!]=[^=][^)]*\)""").containsMatchIn(cleaned)) {
                return "HeroAction.java:$lineNo: error: incompatible types: unexpected assignment in if condition (use ==)"
            }
            val missingNewMatch = Regex("""=\s*([A-Z]\w*)\s*\(""").find(cleaned)
            if (missingNewMatch != null) {
                val ctor = missingNewMatch.groupValues[1]
                val before = cleaned.substring(0, missingNewMatch.range.first)
                val fullAfter = cleaned.substring(missingNewMatch.range.first)
                if (ctor in declaredClasses && !fullAfter.startsWith("= new ") && !before.trimEnd().endsWith("new")) {
                    return "HeroAction.java:$lineNo: error: cannot find symbol method $ctor(...) — 创建对象请使用 new $ctor(...)"
                }
            }
        }
        return null
    }

    // region Lexer
    private enum class TokenKind {
        IDENT, INT_LIT, DOUBLE_LIT, STRING_LIT, CHAR_LIT,
        LPAREN, RPAREN, LBRACE, RBRACE, LBRACKET, RBRACKET,
        SEMICOLON, COMMA, DOT, QUESTION, COLON, AT,
        PLUS, MINUS, STAR, SLASH, PERCENT,
        PLUS_PLUS, MINUS_MINUS,
        PLUS_EQ, MINUS_EQ, STAR_EQ, SLASH_EQ, PERCENT_EQ,
        EQ, EQ_EQ, BANG, BANG_EQ,
        LT, LT_EQ, GT, GT_EQ,
        AMP_AMP, PIPE_PIPE,
        EOF,
    }

    private data class Token(val kind: TokenKind, val text: String, val line: Int)

    private class Lexer(private val src: String) {
        private var pos = 0
        private var line = 1

        fun tokenize(): List<Token> {
            val out = mutableListOf<Token>()
            while (pos < src.length) {
                val c = src[pos]
                if (c == ' ' || c == '\t' || c == '\r') {
                    pos++
                    continue
                }
                if (c == '\n') {
                    line++
                    pos++
                    continue
                }
                if (c == '/' && peek(1) == '/') {
                    while (pos < src.length && src[pos] != '\n') pos++
                    continue
                }
                if (c == '/' && peek(1) == '*') {
                    pos += 2
                    while (pos < src.length && !(src[pos] == '*' && peek(1) == '/')) {
                        if (src[pos] == '\n') line++
                        pos++
                    }
                    pos += 2
                    continue
                }
                if (c == '"') {
                    out.add(readString())
                    continue
                }
                if (c == '\'') {
                    out.add(readChar())
                    continue
                }
                if (c.isDigit()) {
                    out.add(readNumber())
                    continue
                }
                if (c.isLetter() || c == '_' || c == '$') {
                    val start = pos
                    val startLine = line
                    while (pos < src.length && (src[pos].isLetterOrDigit() || src[pos] == '_' || src[pos] == '$')) pos++
                    out.add(Token(TokenKind.IDENT, src.substring(start, pos), startLine))
                    continue
                }
                val startLine = line
                val two = if (pos + 1 < src.length) src.substring(pos, pos + 2) else ""
                val twoKind = when (two) {
                    "++" -> TokenKind.PLUS_PLUS
                    "--" -> TokenKind.MINUS_MINUS
                    "+=" -> TokenKind.PLUS_EQ
                    "-=" -> TokenKind.MINUS_EQ
                    "*=" -> TokenKind.STAR_EQ
                    "/=" -> TokenKind.SLASH_EQ
                    "%=" -> TokenKind.PERCENT_EQ
                    "==" -> TokenKind.EQ_EQ
                    "!=" -> TokenKind.BANG_EQ
                    "<=" -> TokenKind.LT_EQ
                    ">=" -> TokenKind.GT_EQ
                    "&&" -> TokenKind.AMP_AMP
                    "||" -> TokenKind.PIPE_PIPE
                    else -> null
                }
                if (twoKind != null) {
                    out.add(Token(twoKind, two, startLine))
                    pos += 2
                    continue
                }
                val oneKind = when (c) {
                    '(' -> TokenKind.LPAREN
                    ')' -> TokenKind.RPAREN
                    '{' -> TokenKind.LBRACE
                    '}' -> TokenKind.RBRACE
                    '[' -> TokenKind.LBRACKET
                    ']' -> TokenKind.RBRACKET
                    ';' -> TokenKind.SEMICOLON
                    ',' -> TokenKind.COMMA
                    '.' -> TokenKind.DOT
                    '?' -> TokenKind.QUESTION
                    ':' -> TokenKind.COLON
                    '@' -> TokenKind.AT
                    '+' -> TokenKind.PLUS
                    '-' -> TokenKind.MINUS
                    '*' -> TokenKind.STAR
                    '/' -> TokenKind.SLASH
                    '%' -> TokenKind.PERCENT
                    '=' -> TokenKind.EQ
                    '!' -> TokenKind.BANG
                    '<' -> TokenKind.LT
                    '>' -> TokenKind.GT
                    else -> throw ArenaCompileException("HeroAction.java:$startLine: error: illegal character: '$c'")
                }
                out.add(Token(oneKind, c.toString(), startLine))
                pos++
            }
            out.add(Token(TokenKind.EOF, "", line))
            return out
        }

        private fun peek(offset: Int): Char = if (pos + offset < src.length) src[pos + offset] else '\u0000'

        private fun readString(): Token {
            val startLine = line
            pos++ // skip "
            val sb = StringBuilder()
            while (pos < src.length && src[pos] != '"') {
                val c = src[pos++]
                if (c == '\n') throw ArenaCompileException("HeroAction.java:$startLine: error: unclosed string literal")
                if (c == '\\' && pos < src.length) {
                    val esc = src[pos++]
                    sb.append(
                        when (esc) {
                            'n' -> '\n'
                            't' -> '\t'
                            'r' -> '\r'
                            '\\' -> '\\'
                            '"' -> '"'
                            '\'' -> '\''
                            else -> esc
                        }
                    )
                } else {
                    sb.append(c)
                }
            }
            if (pos >= src.length) throw ArenaCompileException("HeroAction.java:$startLine: error: unclosed string literal")
            pos++ // skip closing "
            return Token(TokenKind.STRING_LIT, sb.toString(), startLine)
        }

        private fun readChar(): Token {
            val startLine = line
            pos++ // skip '
            if (pos >= src.length) throw ArenaCompileException("HeroAction.java:$startLine: error: unclosed character literal")
            val ch = if (src[pos] == '\\' && pos + 1 < src.length) {
                pos++
                when (val esc = src[pos++]) {
                    'n' -> '\n'
                    't' -> '\t'
                    '\\' -> '\\'
                    '\'' -> '\''
                    else -> esc
                }
            } else {
                src[pos++]
            }
            if (pos >= src.length || src[pos] != '\'') {
                throw ArenaCompileException("HeroAction.java:$startLine: error: unclosed character literal")
            }
            pos++
            return Token(TokenKind.CHAR_LIT, ch.toString(), startLine)
        }

        private fun readNumber(): Token {
            val start = pos
            val startLine = line
            var isDouble = false
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) {
                if (src[pos] == '.') {
                    if (isDouble) break
                    isDouble = true
                }
                pos++
            }
            if (pos < src.length && src[pos] in listOf('f', 'F', 'd', 'D')) {
                isDouble = true
                pos++
            } else if (pos < src.length && src[pos] in listOf('l', 'L')) {
                pos++
            }
            val text = src.substring(start, pos).trimEnd('f', 'F', 'd', 'D', 'l', 'L')
            return Token(if (isDouble) TokenKind.DOUBLE_LIT else TokenKind.INT_LIT, text, startLine)
        }
    }
    // endregion

    // region AST
    private data class Program(
        val classes: Map<String, ClassDecl>,
        val looseStatements: List<Stmt>,
    )

    private data class FieldDecl(
        val name: String,
        val type: String,
        val isPrivate: Boolean,
        val isFinal: Boolean,
        val isStatic: Boolean,
        val init: Expr?,
        val line: Int,
    )

    private data class Param(val type: String, val name: String)

    private data class MethodDecl(
        val name: String,
        val returnType: String,
        val params: List<Param>,
        val body: BlockStmt,
        val isStatic: Boolean,
        val isPrivate: Boolean,
        val isConstructor: Boolean,
    )

    private data class ClassDecl(
        val name: String,
        val superClass: String?,
        val interfaces: List<String>,
        val isInterface: Boolean,
        val isAbstract: Boolean,
        val fields: List<FieldDecl>,
        val constructors: List<MethodDecl>,
        val methods: List<MethodDecl>,
    )

    private sealed interface Stmt {
        val line: Int
    }

    private data class BlockStmt(val statements: List<Stmt>, override val line: Int) : Stmt
    private data class VarDeclItem(val name: String, val init: Expr?)
    private data class VarDeclStmt(
        val type: String,
        val isFinal: Boolean,
        val items: List<VarDeclItem>,
        override val line: Int,
    ) : Stmt

    private data class ExprStmt(val expr: Expr, override val line: Int) : Stmt
    private data class IfStmt(val condition: Expr, val thenBranch: Stmt, val elseBranch: Stmt?, override val line: Int) : Stmt
    private data class ForStmt(val init: Stmt?, val condition: Expr?, val update: List<Expr>, val body: Stmt, override val line: Int) : Stmt
    private data class WhileStmt(val condition: Expr, val body: Stmt, override val line: Int) : Stmt
    private data class DoWhileStmt(val body: Stmt, val condition: Expr, override val line: Int) : Stmt
    private data class ReturnStmt(val value: Expr?, override val line: Int) : Stmt
    private data class BreakStmt(override val line: Int) : Stmt
    private data class ContinueStmt(override val line: Int) : Stmt

    private sealed interface Expr {
        val line: Int
    }

    private data class LiteralExpr(val value: Any?, override val line: Int) : Expr
    private data class IdentExpr(val name: String, override val line: Int) : Expr
    private data class ThisExpr(override val line: Int) : Expr
    private data class SuperExpr(override val line: Int) : Expr
    private data class AssignExpr(val target: Expr, val op: TokenKind, val value: Expr, override val line: Int) : Expr
    private data class BinaryExpr(val left: Expr, val op: TokenKind, val right: Expr, override val line: Int) : Expr
    private data class UnaryExpr(val op: TokenKind, val expr: Expr, override val line: Int) : Expr
    private data class PostfixExpr(val target: Expr, val op: TokenKind, override val line: Int) : Expr
    private data class TernaryExpr(val cond: Expr, val thenExpr: Expr, val elseExpr: Expr, override val line: Int) : Expr
    private data class CallExpr(val callee: Expr, val args: List<Expr>, override val line: Int) : Expr
    private data class MemberExpr(val target: Expr, val member: String, override val line: Int) : Expr
    private data class IndexExpr(val target: Expr, val index: Expr, override val line: Int) : Expr
    private data class NewObjectExpr(val typeName: String, val args: List<Expr>, override val line: Int) : Expr
    private data class NewArrayExpr(val elementType: String, val dims: List<Expr>, val initializer: ArrayInitExpr?, override val line: Int) : Expr
    private data class ArrayInitExpr(val elements: List<Expr>, override val line: Int) : Expr
    private data class CastExpr(val typeName: String, val expr: Expr, override val line: Int) : Expr
    private data class SuperCtorCallExpr(val args: List<Expr>, override val line: Int) : Expr
    // endregion

    // region Parser
    private class Parser(private val tokens: List<Token>, private val source: String) {
        private var i = 0

        private fun cur(): Token = tokens.getOrElse(i) { tokens.last() }
        private fun peek(offset: Int): Token = tokens.getOrElse(i + offset) { tokens.last() }
        private fun match(kind: TokenKind): Boolean {
            if (cur().kind == kind) {
                i++
                return true
            }
            return false
        }

        private fun expect(kind: TokenKind, message: String): Token {
            val t = cur()
            if (t.kind != kind) {
                val errLine = if (i > 0 && kind == TokenKind.SEMICOLON) tokens[i - 1].line else t.line
                throw ArenaCompileException("HeroAction.java:$errLine: error: $message")
            }
            i++
            return t
        }

        private fun matchIdent(text: String): Boolean {
            if (cur().kind == TokenKind.IDENT && cur().text == text) {
                i++
                return true
            }
            return false
        }

        private fun skipAnnotationsAndImports() {
            while (true) {
                if (cur().kind == TokenKind.IDENT && (cur().text == "package" || cur().text == "import")) {
                    while (cur().kind != TokenKind.SEMICOLON && cur().kind != TokenKind.EOF) i++
                    match(TokenKind.SEMICOLON)
                } else if (cur().kind == TokenKind.AT) {
                    i++
                    if (cur().kind == TokenKind.IDENT) i++
                    if (cur().kind == TokenKind.LPAREN) {
                        var depth = 1
                        i++
                        while (depth > 0 && cur().kind != TokenKind.EOF) {
                            if (cur().kind == TokenKind.LPAREN) depth++
                            else if (cur().kind == TokenKind.RPAREN) depth--
                            i++
                        }
                    }
                } else break
            }
        }

        fun parseProgram(): Program {
            val classes = linkedMapOf<String, ClassDecl>()
            val loose = mutableListOf<Stmt>()
            skipAnnotationsAndImports()
            while (cur().kind != TokenKind.EOF) {
                if (looksLikeTypeDecl()) {
                    val cls = parseClassDecl()
                    classes[cls.name] = cls
                } else {
                    loose.add(parseStmt())
                }
                skipAnnotationsAndImports()
            }
            return Program(classes, loose)
        }

        private fun looksLikeTypeDecl(): Boolean {
            var j = i
            while (j < tokens.size) {
                val t = tokens[j]
                if (t.kind == TokenKind.IDENT && t.text in setOf("public", "private", "protected", "static", "abstract", "final")) {
                    j++
                } else if (t.kind == TokenKind.AT) {
                    j += 2
                } else {
                    return t.kind == TokenKind.IDENT && (t.text == "class" || t.text == "interface")
                }
            }
            return false
        }

        private fun parseModifiers(): Set<String> {
            val mods = mutableSetOf<String>()
            while (true) {
                skipAnnotations()
                if (cur().kind == TokenKind.IDENT && cur().text in setOf("public", "private", "protected", "static", "final", "abstract")) {
                    mods.add(cur().text)
                    i++
                } else break
            }
            return mods
        }

        private fun skipAnnotations() {
            while (cur().kind == TokenKind.AT) {
                i++
                if (cur().kind == TokenKind.IDENT) i++
                if (cur().kind == TokenKind.LPAREN) {
                    var depth = 1
                    i++
                    while (depth > 0 && cur().kind != TokenKind.EOF) {
                        if (cur().kind == TokenKind.LPAREN) depth++
                        else if (cur().kind == TokenKind.RPAREN) depth--
                        i++
                    }
                }
            }
        }

        private fun parseClassDecl(): ClassDecl {
            val mods = parseModifiers()
            val isInterface = matchIdent("interface")
            if (!isInterface) {
                val kw = cur()
                if (!matchIdent("class")) {
                    throw ArenaCompileException("HeroAction.java:${kw.line}: error: expected class or interface")
                }
            }
            val name = expect(TokenKind.IDENT, "expected class name").text
            var superClass: String? = null
            if (matchIdent("extends")) {
                superClass = expect(TokenKind.IDENT, "expected superclass name").text
                if (match(TokenKind.LT)) skipGenerics()
            }
            val interfaces = mutableListOf<String>()
            if (matchIdent("implements")) {
                do {
                    interfaces.add(expect(TokenKind.IDENT, "expected interface name").text)
                    if (match(TokenKind.LT)) skipGenerics()
                } while (match(TokenKind.COMMA))
            }
            expect(TokenKind.LBRACE, "'{' expected")
            val fields = mutableListOf<FieldDecl>()
            val constructors = mutableListOf<MethodDecl>()
            val methods = mutableListOf<MethodDecl>()

            while (cur().kind != TokenKind.RBRACE && cur().kind != TokenKind.EOF) {
                val mMods = parseModifiers()
                val startLine = cur().line
                // Constructor?
                if (cur().kind == TokenKind.IDENT && cur().text == name && peek(1).kind == TokenKind.LPAREN) {
                    i++ // consume name
                    val params = parseParamList()
                    val body = parseBlock()
                    constructors.add(MethodDecl(name, "void", params, body, isStatic = false, isPrivate = "private" in mMods, isConstructor = true))
                    continue
                }
                val type = parseType()
                val memberName = expect(TokenKind.IDENT, "expected member name").text
                if (cur().kind == TokenKind.LPAREN) {
                    val params = parseParamList()
                    val body = if (match(TokenKind.SEMICOLON)) {
                        BlockStmt(emptyList(), startLine)
                    } else {
                        parseBlock()
                    }
                    methods.add(MethodDecl(memberName, type, params, body, isStatic = "static" in mMods, isPrivate = "private" in mMods, isConstructor = false))
                } else {
                    // Field declaration(s)
                    do {
                        val fName = if (fields.isEmpty() || cur().kind != TokenKind.IDENT) memberName else expect(TokenKind.IDENT, "expected field name").text
                        while (match(TokenKind.LBRACKET)) expect(TokenKind.RBRACKET, "']' expected")
                        val init = if (match(TokenKind.EQ)) parseExpr() else null
                        fields.add(
                            FieldDecl(
                                name = fName,
                                type = type,
                                isPrivate = "private" in mMods,
                                isFinal = "final" in mMods,
                                isStatic = "static" in mMods,
                                init = init,
                                line = startLine,
                            )
                        )
                        if (!match(TokenKind.COMMA)) break
                        if (cur().kind == TokenKind.IDENT) {
                            val nextField = cur().text
                            i++
                            val nextInit = if (match(TokenKind.EQ)) parseExpr() else null
                            fields.add(FieldDecl(nextField, type, "private" in mMods, "final" in mMods, "static" in mMods, nextInit, startLine))
                            continue
                        }
                    } while (false)
                    expect(TokenKind.SEMICOLON, "';' expected")
                }
            }
            expect(TokenKind.RBRACE, "'}' expected")
            return ClassDecl(
                name = name,
                superClass = superClass,
                interfaces = interfaces,
                isInterface = isInterface,
                isAbstract = "abstract" in mods,
                fields = fields,
                constructors = constructors,
                methods = methods,
            )
        }

        private fun parseParamList(): List<Param> {
            expect(TokenKind.LPAREN, "'(' expected")
            val params = mutableListOf<Param>()
            if (cur().kind != TokenKind.RPAREN) {
                do {
                    if (cur().kind == TokenKind.IDENT && cur().text == "final") i++
                    val type = parseType()
                    val name = expect(TokenKind.IDENT, "expected parameter name").text
                    while (match(TokenKind.LBRACKET)) expect(TokenKind.RBRACKET, "']' expected")
                    params.add(Param(type, name))
                } while (match(TokenKind.COMMA))
            }
            expect(TokenKind.RPAREN, "')' expected")
            return params
        }

        private fun skipGenerics() {
            var depth = 1
            while (depth > 0 && cur().kind != TokenKind.EOF) {
                if (cur().kind == TokenKind.LT) depth++
                else if (cur().kind == TokenKind.GT) depth--
                i++
            }
        }

        private fun parseType(): String {
            val base = expect(TokenKind.IDENT, "expected type name").text
            val sb = StringBuilder(base)
            while (cur().kind == TokenKind.DOT && peek(1).kind == TokenKind.IDENT) {
                i++
                sb.append('.').append(expect(TokenKind.IDENT, "expected type segment").text)
            }
            if (match(TokenKind.LT)) {
                skipGenerics()
            }
            while (cur().kind == TokenKind.LBRACKET && peek(1).kind == TokenKind.RBRACKET) {
                i += 2
                sb.append("[]")
            }
            return sb.toString()
        }

        private fun parseBlock(): BlockStmt {
            val startLine = expect(TokenKind.LBRACE, "'{' expected").line
            val stmts = mutableListOf<Stmt>()
            while (cur().kind != TokenKind.RBRACE && cur().kind != TokenKind.EOF) {
                if (match(TokenKind.SEMICOLON)) continue
                stmts.add(parseStmt())
            }
            expect(TokenKind.RBRACE, "'}' expected")
            return BlockStmt(stmts, startLine)
        }

        private fun parseStmt(): Stmt {
            val t = cur()
            return when {
                t.kind == TokenKind.LBRACE -> parseBlock()
                t.kind == TokenKind.IDENT && t.text == "if" -> parseIf()
                t.kind == TokenKind.IDENT && t.text == "for" -> parseFor()
                t.kind == TokenKind.IDENT && t.text == "while" -> parseWhile()
                t.kind == TokenKind.IDENT && t.text == "do" -> parseDoWhile()
                t.kind == TokenKind.IDENT && t.text == "return" -> {
                    i++
                    val expr = if (cur().kind == TokenKind.SEMICOLON) null else parseExpr()
                    expect(TokenKind.SEMICOLON, "';' expected")
                    ReturnStmt(expr, t.line)
                }
                t.kind == TokenKind.IDENT && t.text == "break" -> {
                    i++
                    expect(TokenKind.SEMICOLON, "';' expected")
                    BreakStmt(t.line)
                }
                t.kind == TokenKind.IDENT && t.text == "continue" -> {
                    i++
                    expect(TokenKind.SEMICOLON, "';' expected")
                    ContinueStmt(t.line)
                }
                t.kind == TokenKind.IDENT && t.text == "super" && peek(1).kind == TokenKind.LPAREN -> {
                    i++
                    val args = parseArgs()
                    expect(TokenKind.SEMICOLON, "';' expected")
                    ExprStmt(SuperCtorCallExpr(args, t.line), t.line)
                }
                looksLikeVarDecl() -> parseVarDecl(expectSemicolon = true)
                else -> {
                    val expr = parseExpr()
                    expect(TokenKind.SEMICOLON, "';' expected")
                    ExprStmt(expr, t.line)
                }
            }
        }

        private fun looksLikeVarDecl(): Boolean {
            var j = i
            if (tokens.getOrNull(j)?.let { it.kind == TokenKind.IDENT && it.text == "final" } == true) j++
            val t0 = tokens.getOrNull(j) ?: return false
            if (t0.kind != TokenKind.IDENT) return false
            if (t0.text in setOf("return", "if", "else", "for", "while", "do", "break", "continue", "new", "true", "false", "null", "this", "super")) {
                return false
            }
            if (t0.text in PRIMITIVE_TYPES) return true
            j++
            if (tokens.getOrNull(j)?.kind == TokenKind.LT) {
                var depth = 1
                j++
                while (depth > 0 && j < tokens.size) {
                    if (tokens[j].kind == TokenKind.LT) depth++
                    else if (tokens[j].kind == TokenKind.GT) depth--
                    j++
                }
            }
            while (tokens.getOrNull(j)?.kind == TokenKind.LBRACKET && tokens.getOrNull(j + 1)?.kind == TokenKind.RBRACKET) {
                j += 2
            }
            return tokens.getOrNull(j)?.kind == TokenKind.IDENT
        }

        private fun parseVarDecl(expectSemicolon: Boolean): VarDeclStmt {
            val startLine = cur().line
            val isFinal = matchIdent("final")
            val type = parseType()
            val items = mutableListOf<VarDeclItem>()
            do {
                val name = expect(TokenKind.IDENT, "expected variable name").text
                while (match(TokenKind.LBRACKET)) expect(TokenKind.RBRACKET, "']' expected")
                val init = if (match(TokenKind.EQ)) {
                    if (cur().kind == TokenKind.LBRACE) parseArrayInit() else parseExpr()
                } else null
                items.add(VarDeclItem(name, init))
            } while (match(TokenKind.COMMA))
            if (expectSemicolon) expect(TokenKind.SEMICOLON, "';' expected")
            return VarDeclStmt(type, isFinal, items, startLine)
        }

        private fun parseArrayInit(): ArrayInitExpr {
            val startLine = expect(TokenKind.LBRACE, "'{' expected").line
            val elems = mutableListOf<Expr>()
            if (cur().kind != TokenKind.RBRACE) {
                do {
                    if (cur().kind == TokenKind.RBRACE) break
                    elems.add(if (cur().kind == TokenKind.LBRACE) parseArrayInit() else parseExpr())
                } while (match(TokenKind.COMMA))
            }
            expect(TokenKind.RBRACE, "'}' expected")
            return ArrayInitExpr(elems, startLine)
        }

        private fun parseIf(): IfStmt {
            val line = expect(TokenKind.IDENT, "if expected").line
            expect(TokenKind.LPAREN, "'(' expected")
            val cond = parseExpr()
            expect(TokenKind.RPAREN, "')' expected")
            val thenBr = parseStmt()
            val elseBr = if (matchIdent("else")) parseStmt() else null
            return IfStmt(cond, thenBr, elseBr, line)
        }

        private fun parseFor(): ForStmt {
            val line = expect(TokenKind.IDENT, "for expected").line
            expect(TokenKind.LPAREN, "'(' expected")
            val init: Stmt? = when {
                match(TokenKind.SEMICOLON) -> null
                looksLikeVarDecl() -> parseVarDecl(expectSemicolon = true)
                else -> {
                    val expr = parseExpr()
                    expect(TokenKind.SEMICOLON, "';' expected")
                    ExprStmt(expr, line)
                }
            }
            val cond: Expr? = if (cur().kind == TokenKind.SEMICOLON) null else parseExpr()
            expect(TokenKind.SEMICOLON, "';' expected")
            val updates = mutableListOf<Expr>()
            if (cur().kind != TokenKind.RPAREN) {
                do {
                    updates.add(parseExpr())
                } while (match(TokenKind.COMMA))
            }
            expect(TokenKind.RPAREN, "')' expected")
            val body = parseStmt()
            return ForStmt(init, cond, updates, body, line)
        }

        private fun parseWhile(): WhileStmt {
            val line = expect(TokenKind.IDENT, "while expected").line
            expect(TokenKind.LPAREN, "'(' expected")
            val cond = parseExpr()
            expect(TokenKind.RPAREN, "')' expected")
            val body = parseStmt()
            return WhileStmt(cond, body, line)
        }

        private fun parseDoWhile(): DoWhileStmt {
            val line = expect(TokenKind.IDENT, "do expected").line
            val body = parseStmt()
            if (!matchIdent("while")) throw ArenaCompileException("HeroAction.java:$line: error: while expected")
            expect(TokenKind.LPAREN, "'(' expected")
            val cond = parseExpr()
            expect(TokenKind.RPAREN, "')' expected")
            expect(TokenKind.SEMICOLON, "';' expected")
            return DoWhileStmt(body, cond, line)
        }

        private fun parseArgs(): List<Expr> {
            expect(TokenKind.LPAREN, "'(' expected")
            val args = mutableListOf<Expr>()
            if (cur().kind != TokenKind.RPAREN) {
                do {
                    args.add(parseExpr())
                } while (match(TokenKind.COMMA))
            }
            expect(TokenKind.RPAREN, "')' expected")
            return args
        }

        private fun parseExpr(): Expr = parseAssignment()

        private fun parseAssignment(): Expr {
            val left = parseTernary()
            val k = cur().kind
            if (k in setOf(TokenKind.EQ, TokenKind.PLUS_EQ, TokenKind.MINUS_EQ, TokenKind.STAR_EQ, TokenKind.SLASH_EQ, TokenKind.PERCENT_EQ)) {
                val opLine = cur().line
                i++
                val value = parseAssignment()
                return AssignExpr(left, k, value, opLine)
            }
            return left
        }

        private fun parseTernary(): Expr {
            val cond = parseOr()
            if (match(TokenKind.QUESTION)) {
                val t = parseExpr()
                expect(TokenKind.COLON, "':' expected")
                val f = parseExpr()
                return TernaryExpr(cond, t, f, cond.line)
            }
            return cond
        }

        private fun parseOr(): Expr {
            var left = parseAnd()
            while (match(TokenKind.PIPE_PIPE)) {
                val right = parseAnd()
                left = BinaryExpr(left, TokenKind.PIPE_PIPE, right, left.line)
            }
            return left
        }

        private fun parseAnd(): Expr {
            var left = parseEquality()
            while (match(TokenKind.AMP_AMP)) {
                val right = parseEquality()
                left = BinaryExpr(left, TokenKind.AMP_AMP, right, left.line)
            }
            return left
        }

        private fun parseEquality(): Expr {
            var left = parseRelational()
            while (cur().kind == TokenKind.EQ_EQ || cur().kind == TokenKind.BANG_EQ) {
                val op = cur().kind
                i++
                val right = parseRelational()
                left = BinaryExpr(left, op, right, left.line)
            }
            return left
        }

        private fun parseRelational(): Expr {
            var left = parseAdditive()
            while (cur().kind in setOf(TokenKind.LT, TokenKind.LT_EQ, TokenKind.GT, TokenKind.GT_EQ)) {
                val op = cur().kind
                i++
                val right = parseAdditive()
                left = BinaryExpr(left, op, right, left.line)
            }
            return left
        }

        private fun parseAdditive(): Expr {
            var left = parseMultiplicative()
            while (cur().kind == TokenKind.PLUS || cur().kind == TokenKind.MINUS) {
                val op = cur().kind
                i++
                val right = parseMultiplicative()
                left = BinaryExpr(left, op, right, left.line)
            }
            return left
        }

        private fun parseMultiplicative(): Expr {
            var left = parseUnary()
            while (cur().kind in setOf(TokenKind.STAR, TokenKind.SLASH, TokenKind.PERCENT)) {
                val op = cur().kind
                i++
                val right = parseUnary()
                left = BinaryExpr(left, op, right, left.line)
            }
            return left
        }

        private fun parseUnary(): Expr {
            val t = cur()
            if (t.kind in setOf(TokenKind.BANG, TokenKind.MINUS, TokenKind.PLUS, TokenKind.PLUS_PLUS, TokenKind.MINUS_MINUS)) {
                i++
                return UnaryExpr(t.kind, parseUnary(), t.line)
            }
            // Simple cast: (int) x
            if (t.kind == TokenKind.LPAREN && peek(1).kind == TokenKind.IDENT && peek(1).text in PRIMITIVE_TYPES && peek(2).kind == TokenKind.RPAREN) {
                val castType = peek(1).text
                i += 3
                return CastExpr(castType, parseUnary(), t.line)
            }
            return parsePostfix()
        }

        private fun parsePostfix(): Expr {
            var expr = parsePrimary()
            while (true) {
                when (cur().kind) {
                    TokenKind.DOT -> {
                        val line = cur().line
                        i++
                        val member = expect(TokenKind.IDENT, "expected member name").text
                        expr = MemberExpr(expr, member, line)
                    }
                    TokenKind.LPAREN -> {
                        val line = cur().line
                        val args = parseArgs()
                        expr = CallExpr(expr, args, line)
                    }
                    TokenKind.LBRACKET -> {
                        val line = cur().line
                        i++
                        val idx = parseExpr()
                        expect(TokenKind.RBRACKET, "']' expected")
                        expr = IndexExpr(expr, idx, line)
                    }
                    TokenKind.PLUS_PLUS, TokenKind.MINUS_MINUS -> {
                        val op = cur().kind
                        val line = cur().line
                        i++
                        expr = PostfixExpr(expr, op, line)
                    }
                    else -> break
                }
            }
            return expr
        }

        private fun parsePrimary(): Expr {
            val t = cur()
            return when (t.kind) {
                TokenKind.INT_LIT -> {
                    i++
                    LiteralExpr(t.text.toIntOrNull() ?: t.text.toLongOrNull()?.toInt() ?: 0, t.line)
                }
                TokenKind.DOUBLE_LIT -> {
                    i++
                    LiteralExpr(t.text.toDoubleOrNull() ?: 0.0, t.line)
                }
                TokenKind.STRING_LIT -> {
                    i++
                    LiteralExpr(t.text, t.line)
                }
                TokenKind.CHAR_LIT -> {
                    i++
                    LiteralExpr(t.text.firstOrNull() ?: '\u0000', t.line)
                }
                TokenKind.LPAREN -> {
                    i++
                    val e = parseExpr()
                    expect(TokenKind.RPAREN, "')' expected")
                    e
                }
                TokenKind.LBRACE -> parseArrayInit()
                TokenKind.IDENT -> when (t.text) {
                    "true" -> { i++; LiteralExpr(true, t.line) }
                    "false" -> { i++; LiteralExpr(false, t.line) }
                    "null" -> { i++; LiteralExpr(null, t.line) }
                    "this" -> { i++; ThisExpr(t.line) }
                    "super" -> { i++; SuperExpr(t.line) }
                    "new" -> {
                        i++
                        val typeName = expect(TokenKind.IDENT, "expected class/type name").text
                        if (match(TokenKind.LT)) skipGenerics()
                        if (cur().kind == TokenKind.LBRACKET) {
                            val dims = mutableListOf<Expr>()
                            while (match(TokenKind.LBRACKET)) {
                                if (cur().kind == TokenKind.RBRACKET) {
                                    dims.add(LiteralExpr(-1, t.line))
                                } else {
                                    dims.add(parseExpr())
                                }
                                expect(TokenKind.RBRACKET, "']' expected")
                            }
                            val init = if (cur().kind == TokenKind.LBRACE) parseArrayInit() else null
                            NewArrayExpr(typeName, dims, init, t.line)
                        } else {
                            val args = parseArgs()
                            NewObjectExpr(typeName, args, t.line)
                        }
                    }
                    else -> { i++; IdentExpr(t.text, t.line) }
                }
                else -> throw ArenaCompileException("HeroAction.java:${t.line}: error: unexpected token '${t.text}'")
            }
        }
    }
    // endregion

    // region Runtime
    private class Env(val parent: Env? = null) {
        private val vars = linkedMapOf<String, VarSlot>()

        class VarSlot(var value: Any?, val isFinal: Boolean)

        fun define(name: String, value: Any?, isFinal: Boolean = false) {
            vars[name] = VarSlot(value, isFinal)
        }

        fun getSlot(name: String): VarSlot? = vars[name] ?: parent?.getSlot(name)
    }

    private class JavaInstance(
        val classDecl: ClassDecl,
        val fields: MutableMap<String, Any?> = linkedMapOf(),
        val fieldPrivates: MutableSet<String> = mutableSetOf(),
    )

    private class HeroSentinel
    private class SystemOutSentinel
    private class SystemSentinel

    private class ReturnSignal(val value: Any?) : RuntimeException(null, null, false, false)
    private class BreakSignal : RuntimeException(null, null, false, false)
    private class ContinueSignal : RuntimeException(null, null, false, false)

    private class Interpreter(
        private val world: ArenaWorld,
        private val program: Program,
    ) {
        private val heroSentinel = HeroSentinel()
        private val systemOut = SystemOutSentinel()
        private val systemObj = SystemSentinel()
        private var evalSteps = 0

        private fun tick(line: Int) {
            evalSteps++
            if (evalSteps > MAX_EVAL_STEPS) {
                throw ArenaRuntimeException("RuntimeException: 超过最大执行步数 ($MAX_EVAL_STEPS)，请检查是否出现死循环！")
            }
        }

        fun runEntryPoint() {
            val actionCls = program.classes["HeroAction"]
            if (actionCls != null) {
                val runMethod = actionCls.methods.firstOrNull { it.name == "run" }
                    ?: throw ArenaCompileException("HeroAction.java:1: error: cannot find symbol method run(Hero)")
                val actionInstance = instantiate(actionCls, emptyList(), 1)
                val args = if (runMethod.params.isNotEmpty()) listOf(heroSentinel) else emptyList()
                invokeMethod(actionInstance, actionCls, runMethod, args, callerClass = actionCls.name)
            } else if (program.looseStatements.isNotEmpty()) {
                val env = Env()
                env.define("hero", heroSentinel)
                for (stmt in program.looseStatements) {
                    execStmt(stmt, env, null, null)
                }
            } else {
                throw ArenaCompileException("HeroAction.java:1: error: cannot find symbol class HeroAction")
            }
        }

        private fun classChain(cls: ClassDecl): List<ClassDecl> {
            val chain = mutableListOf<ClassDecl>()
            var cur: ClassDecl? = cls
            while (cur != null) {
                chain.add(0, cur)
                cur = cur.superClass?.let { program.classes[it] }
            }
            return chain
        }

        private fun instantiate(cls: ClassDecl, args: List<Any?>, line: Int): JavaInstance {
            if (cls.isAbstract || cls.isInterface) {
                throw ArenaCompileException("HeroAction.java:$line: error: ${cls.name} is abstract; cannot be instantiated")
            }
            val instance = JavaInstance(cls)
            // Pre-initialize inherited and declared fields
            for (c in classChain(cls)) {
                for (f in c.fields) {
                    val defaultVal: Any? = if (f.init != null) {
                        evalExpr(f.init, Env(), instance, c.name)
                    } else {
                        defaultForType(f.type)
                    }
                    instance.fields[f.name] = defaultVal
                    if (f.isPrivate) instance.fieldPrivates.add("${c.name}.${f.name}")
                }
                if (c.superClass == "Companion") {
                    instance.fields.putIfAbsent("_companionName", "伙伴")
                    instance.fields.putIfAbsent("_companionElement", "neutral")
                }
            }
            val ctor = cls.constructors.firstOrNull { it.params.size == args.size }
                ?: cls.constructors.firstOrNull()
            if (ctor != null) {
                invokeMethod(instance, cls, ctor, args, callerClass = cls.name)
            }
            return instance
        }

        private fun findMethod(cls: ClassDecl, name: String, argCount: Int): Pair<ClassDecl, MethodDecl>? {
            var cur: ClassDecl? = cls
            while (cur != null) {
                val found = cur.methods.firstOrNull { it.name == name && it.params.size == argCount }
                    ?: cur.methods.firstOrNull { it.name == name }
                if (found != null) return cur to found
                cur = cur.superClass?.let { program.classes[it] }
            }
            return null
        }

        private fun invokeMethod(
            instance: JavaInstance,
            definingClass: ClassDecl,
            method: MethodDecl,
            args: List<Any?>,
            callerClass: String?,
        ): Any? {
            val env = Env()
            method.params.forEachIndexed { idx, p ->
                env.define(p.name, args.getOrNull(idx))
            }
            return try {
                execBlock(method.body, env, instance, definingClass.name)
                null
            } catch (ret: ReturnSignal) {
                ret.value
            }
        }

        private fun execBlock(block: BlockStmt, env: Env, self: JavaInstance?, ownerClass: String?) {
            val scope = Env(env)
            for (s in block.statements) {
                execStmt(s, scope, self, ownerClass)
            }
        }

        private fun execStmt(stmt: Stmt, env: Env, self: JavaInstance?, ownerClass: String?) {
            tick(stmt.line)
            when (stmt) {
                is BlockStmt -> execBlock(stmt, env, self, ownerClass)
                is VarDeclStmt -> {
                    for (item in stmt.items) {
                        val v = if (item.init != null) evalExpr(item.init, env, self, ownerClass)
                        else defaultForType(stmt.type)
                        env.define(item.name, v, stmt.isFinal)
                    }
                }
                is ExprStmt -> evalExpr(stmt.expr, env, self, ownerClass)
                is IfStmt -> {
                    if (asBool(evalExpr(stmt.condition, env, self, ownerClass))) {
                        execStmt(stmt.thenBranch, env, self, ownerClass)
                    } else if (stmt.elseBranch != null) {
                        execStmt(stmt.elseBranch, env, self, ownerClass)
                    }
                }
                is ForStmt -> {
                    val loopEnv = Env(env)
                    stmt.init?.let { execStmt(it, loopEnv, self, ownerClass) }
                    while (stmt.condition == null || asBool(evalExpr(stmt.condition, loopEnv, self, ownerClass))) {
                        tick(stmt.line)
                        try {
                            execStmt(stmt.body, loopEnv, self, ownerClass)
                        } catch (_: BreakSignal) {
                            break
                        } catch (_: ContinueSignal) {
                            // fall through to update
                        }
                        for (u in stmt.update) evalExpr(u, loopEnv, self, ownerClass)
                    }
                }
                is WhileStmt -> {
                    while (asBool(evalExpr(stmt.condition, env, self, ownerClass))) {
                        tick(stmt.line)
                        try {
                            execStmt(stmt.body, env, self, ownerClass)
                        } catch (_: BreakSignal) {
                            break
                        } catch (_: ContinueSignal) {
                            continue
                        }
                    }
                }
                is DoWhileStmt -> {
                    do {
                        tick(stmt.line)
                        try {
                            execStmt(stmt.body, env, self, ownerClass)
                        } catch (_: BreakSignal) {
                            break
                        } catch (_: ContinueSignal) {
                            // continue to condition
                        }
                    } while (asBool(evalExpr(stmt.condition, env, self, ownerClass)))
                }
                is ReturnStmt -> {
                    val valResult = stmt.value?.let { evalExpr(it, env, self, ownerClass) }
                    throw ReturnSignal(valResult)
                }
                is BreakStmt -> throw BreakSignal()
                is ContinueStmt -> throw ContinueSignal()
            }
        }

        private fun evalExpr(expr: Expr, env: Env, self: JavaInstance?, ownerClass: String?): Any? {
            tick(expr.line)
            return when (expr) {
                is LiteralExpr -> expr.value
                is ThisExpr -> self ?: throw ArenaCompileException("HeroAction.java:${expr.line}: error: non-static variable this cannot be referenced from a static context")
                is SuperExpr -> self
                is IdentExpr -> {
                    if (expr.name == "System") return systemObj
                    val slot = env.getSlot(expr.name)
                    if (slot != null) return slot.value
                    if (self != null && self.fields.containsKey(expr.name)) {
                        return self.fields[expr.name]
                    }
                    throw ArenaCompileException("HeroAction.java:${expr.line}: error: cannot find symbol variable ${expr.name}")
                }
                is SuperCtorCallExpr -> {
                    val args = expr.args.map { evalExpr(it, env, self, ownerClass) }
                    val curDecl = ownerClass?.let { program.classes[it] }
                    val superName = curDecl?.superClass
                    if (superName == "Companion" && self != null) {
                        self.fields["_companionName"] = args.getOrNull(0)?.toString() ?: "伙伴"
                        self.fields["_companionElement"] = args.getOrNull(1)?.toString() ?: "neutral"
                    } else if (superName != null && self != null) {
                        val superCls = program.classes[superName]
                        val superCtor = superCls?.constructors?.firstOrNull { it.params.size == args.size }
                        if (superCls != null && superCtor != null) {
                            invokeMethod(self, superCls, superCtor, args, callerClass = ownerClass)
                        }
                    }
                    null
                }
                is ArrayInitExpr -> expr.elements.map { evalExpr(it, env, self, ownerClass) }.toMutableList()
                is NewArrayExpr -> {
                    if (expr.initializer != null) {
                        evalExpr(expr.initializer, env, self, ownerClass)
                    } else {
                        allocateArray(expr.dims.map { asInt(evalExpr(it, env, self, ownerClass)) }, expr.elementType)
                    }
                }
                is NewObjectExpr -> {
                    val args = expr.args.map { evalExpr(it, env, self, ownerClass) }
                    when (expr.typeName) {
                        "ArrayList" -> mutableListOf<Any?>()
                        "Companion", "Elemental" ->
                            throw ArenaCompileException("HeroAction.java:${expr.line}: error: ${expr.typeName} is abstract; cannot be instantiated")
                        else -> {
                            val cls = program.classes[expr.typeName]
                                ?: throw ArenaCompileException("HeroAction.java:${expr.line}: error: cannot find symbol class ${expr.typeName}")
                            instantiate(cls, args, expr.line)
                        }
                    }
                }
                is CastExpr -> {
                    val v = evalExpr(expr.expr, env, self, ownerClass)
                    when (expr.typeName) {
                        "int" -> asInt(v)
                        "double", "float" -> asDouble(v)
                        "char" -> if (v is Number) v.toInt().toChar() else v.toString().firstOrNull() ?: '\u0000'
                        "boolean" -> asBool(v)
                        else -> v
                    }
                }
                is IndexExpr -> {
                    val target = evalExpr(expr.target, env, self, ownerClass)
                    val idx = asInt(evalExpr(expr.index, env, self, ownerClass))
                    if (target is MutableList<*>) {
                        if (idx < 0 || idx >= target.size) {
                            throw ArenaRuntimeException("ArrayIndexOutOfBoundsException: Index $idx out of bounds for length ${target.size}")
                        }
                        target[idx]
                    } else {
                        throw ArenaRuntimeException("NullPointerException: 无法对非数组对象使用下标 [$idx]")
                    }
                }
                is MemberExpr -> {
                    val target = evalExpr(expr.target, env, self, ownerClass)
                    when {
                        target is SystemSentinel && expr.member == "out" -> systemOut
                        target is MutableList<*> && expr.member == "length" -> target.size
                        target is JavaInstance -> {
                            checkFieldAccess(target, expr.member, ownerClass, expr.line)
                            target.fields[expr.member]
                                ?: if (target.fields.containsKey(expr.member)) null
                                else throw ArenaCompileException("HeroAction.java:${expr.line}: error: cannot find symbol variable ${expr.member}")
                        }
                        target == null -> throw ArenaRuntimeException("NullPointerException: cannot read field '${expr.member}' of null")
                        else -> throw ArenaCompileException("HeroAction.java:${expr.line}: error: cannot find symbol ${expr.member}")
                    }
                }
                is CallExpr -> evalCall(expr, env, self, ownerClass)
                is AssignExpr -> evalAssign(expr, env, self, ownerClass)
                is UnaryExpr -> evalUnary(expr, env, self, ownerClass)
                is PostfixExpr -> evalPostfix(expr, env, self, ownerClass)
                is BinaryExpr -> evalBinary(expr, env, self, ownerClass)
                is TernaryExpr -> {
                    if (asBool(evalExpr(expr.cond, env, self, ownerClass))) {
                        evalExpr(expr.thenExpr, env, self, ownerClass)
                    } else {
                        evalExpr(expr.elseExpr, env, self, ownerClass)
                    }
                }
            }
        }

        private fun checkFieldAccess(target: JavaInstance, field: String, callerClass: String?, line: Int) {
            val privKey = target.fieldPrivates.firstOrNull { it.endsWith(".$field") } ?: return
            val owner = privKey.substringBeforeLast('.')
            if (callerClass != owner) {
                throw ArenaCompileException("HeroAction.java:$line: error: $field has private access in $owner")
            }
        }

        @Suppress("UNCHECKED_CAST")
        private fun evalCall(call: CallExpr, env: Env, self: JavaInstance?, ownerClass: String?): Any? {
            val args = call.args.map { evalExpr(it, env, self, ownerClass) }
            when (val callee = call.callee) {
                is IdentExpr -> {
                    if (self != null) {
                        val found = findMethod(self.classDecl, callee.name, args.size)
                        if (found != null) {
                            return invokeMethod(self, found.first, found.second, args, callerClass = ownerClass)
                        }
                    }
                    throw ArenaCompileException("HeroAction.java:${call.line}: error: cannot find symbol method ${callee.name}()")
                }
                is MemberExpr -> {
                    val isSuperCall = callee.target is SuperExpr
                    val target = evalExpr(callee.target, env, self, ownerClass)
                    when (target) {
                        is SystemOutSentinel -> {
                            val text = args.joinToString("") { valueToString(it) }
                            world.printLine(text)
                            return null
                        }
                        is HeroSentinel -> return invokeHeroMethod(callee.member, args, call.line)
                        is MutableList<*> -> {
                            val list = target as MutableList<Any?>
                            return when (callee.member) {
                                "add" -> { list.add(args.firstOrNull()); true }
                                "size" -> list.size
                                "get" -> {
                                    val idx = asInt(args.firstOrNull())
                                    if (idx < 0 || idx >= list.size) {
                                        throw ArenaRuntimeException("IndexOutOfBoundsException: Index $idx out of bounds for length ${list.size}")
                                    }
                                    list[idx]
                                }
                                "remove" -> {
                                    val a0 = args.firstOrNull()
                                    if (a0 is Int && a0 in list.indices) list.removeAt(a0) else list.remove(a0)
                                }
                                "isEmpty" -> list.isEmpty()
                                "clear" -> { list.clear(); null }
                                else -> throw ArenaCompileException("HeroAction.java:${call.line}: error: cannot find symbol method ${callee.member}")
                            }
                        }
                        is String -> return when (callee.member) {
                            "length" -> target.length
                            "equals" -> target == valueToString(args.firstOrNull())
                            "substring" -> {
                                val s = asInt(args.getOrNull(0))
                                val e = if (args.size > 1) asInt(args[1]) else target.length
                                target.substring(s.coerceIn(0, target.length), e.coerceIn(s, target.length))
                            }
                            else -> throw ArenaCompileException("HeroAction.java:${call.line}: error: cannot find symbol method ${callee.member}")
                        }
                        is JavaInstance -> {
                            if (callee.member == "getName" && target.fields.containsKey("_companionName")) {
                                return target.fields["_companionName"]
                            }
                            if (callee.member == "getElement" && target.fields.containsKey("_companionElement")) {
                                return target.fields["_companionElement"]
                            }
                            val searchStart = if (isSuperCall && ownerClass != null) {
                                program.classes[ownerClass]?.superClass?.let { program.classes[it] } ?: target.classDecl
                            } else {
                                target.classDecl
                            }
                            val found = findMethod(searchStart, callee.member, args.size)
                                ?: throw ArenaCompileException("HeroAction.java:${call.line}: error: cannot find symbol method ${callee.member}")
                            return invokeMethod(target, found.first, found.second, args, callerClass = ownerClass)
                        }
                        null -> throw ArenaRuntimeException("NullPointerException: cannot invoke '${callee.member}()' on null")
                        else -> throw ArenaCompileException("HeroAction.java:${call.line}: error: cannot find symbol method ${callee.member}")
                    }
                }
                else -> throw ArenaCompileException("HeroAction.java:${call.line}: error: invalid method call")
            }
        }

        private fun invokeHeroMethod(name: String, args: List<Any?>, line: Int): Any? {
            return when (name) {
                "moveRight" -> { world.moveRight(if (args.isEmpty()) 1 else asInt(args[0])); null }
                "moveLeft" -> { world.moveLeft(if (args.isEmpty()) 1 else asInt(args[0])); null }
                "moveUp" -> { world.moveUp(if (args.isEmpty()) 1 else asInt(args[0])); null }
                "moveDown" -> { world.moveDown(if (args.isEmpty()) 1 else asInt(args[0])); null }
                "canMove" -> world.canMove(args.firstOrNull()?.toString() ?: "right")
                "hasEnemyAhead" -> world.hasEnemyAhead()
                "collectGem" -> { world.collectGem(); null }
                "attack" -> {
                    if (args.isEmpty()) world.attack()
                    else world.attack(args[0]?.toString() ?: "right")
                    null
                }
                "unlockDoor" -> { world.unlockDoor(asInt(args.firstOrNull())); null }
                "say" -> { world.say(valueToString(args.firstOrNull())); null }
                "logVar" -> {
                    world.logVar(valueToString(args.getOrNull(0)), valueToString(args.getOrNull(1)))
                    null
                }
                "summon" -> {
                    val comp = args.firstOrNull() as? JavaInstance
                        ?: throw ArenaRuntimeException("NullPointerException: summon 参数不能为空")
                    val cname = comp.fields["_companionName"]?.toString() ?: comp.classDecl.name
                    val celem = comp.fields["_companionElement"]?.toString() ?: "neutral"
                    world.summonEvent(cname, celem)
                    val skill = findMethod(comp.classDecl, "skill", 1)
                    if (skill != null) {
                        invokeMethod(comp, skill.first, skill.second, listOf(heroSentinel), callerClass = comp.classDecl.name)
                    }
                    null
                }
                "getX" -> world.heroX
                "getY" -> world.heroY
                "getHp" -> world.heroHp
                "getCollectedGems" -> world.collectedGems
                else -> throw ArenaCompileException("HeroAction.java:$line: error: cannot find symbol method $name on Hero")
            }
        }

        private fun evalAssign(expr: AssignExpr, env: Env, self: JavaInstance?, ownerClass: String?): Any? {
            val rhs = evalExpr(expr.value, env, self, ownerClass)
            val current = if (expr.op == TokenKind.EQ) null else evalExpr(expr.target, env, self, ownerClass)
            val next = when (expr.op) {
                TokenKind.EQ -> rhs
                TokenKind.PLUS_EQ -> applyPlus(current, rhs)
                TokenKind.MINUS_EQ -> applyNumOp(current, rhs, TokenKind.MINUS)
                TokenKind.STAR_EQ -> applyNumOp(current, rhs, TokenKind.STAR)
                TokenKind.SLASH_EQ -> applyNumOp(current, rhs, TokenKind.SLASH)
                TokenKind.PERCENT_EQ -> applyNumOp(current, rhs, TokenKind.PERCENT)
                else -> rhs
            }
            writeTarget(expr.target, next, env, self, ownerClass, expr.line)
            return next
        }

        @Suppress("UNCHECKED_CAST")
        private fun writeTarget(target: Expr, value: Any?, env: Env, self: JavaInstance?, ownerClass: String?, line: Int) {
            when (target) {
                is IdentExpr -> {
                    val slot = env.getSlot(target.name)
                    if (slot != null) {
                        if (slot.isFinal) throw ArenaCompileException("HeroAction.java:$line: error: cannot assign a value to final variable ${target.name}")
                        slot.value = value
                        return
                    }
                    if (self != null && self.fields.containsKey(target.name)) {
                        self.fields[target.name] = value
                        return
                    }
                    throw ArenaCompileException("HeroAction.java:$line: error: cannot find symbol variable ${target.name}")
                }
                is MemberExpr -> {
                    val inst = evalExpr(target.target, env, self, ownerClass) as? JavaInstance
                        ?: throw ArenaRuntimeException("NullPointerException: cannot assign field '${target.member}'")
                    checkFieldAccess(inst, target.member, ownerClass, line)
                    inst.fields[target.member] = value
                }
                is IndexExpr -> {
                    val list = evalExpr(target.target, env, self, ownerClass) as? MutableList<Any?>
                        ?: throw ArenaRuntimeException("NullPointerException: array is null")
                    val idx = asInt(evalExpr(target.index, env, self, ownerClass))
                    if (idx < 0 || idx >= list.size) {
                        throw ArenaRuntimeException("ArrayIndexOutOfBoundsException: Index $idx out of bounds for length ${list.size}")
                    }
                    list[idx] = value
                }
                else -> throw ArenaCompileException("HeroAction.java:$line: error: invalid assignment target")
            }
        }

        private fun evalUnary(expr: UnaryExpr, env: Env, self: JavaInstance?, ownerClass: String?): Any? {
            return when (expr.op) {
                TokenKind.BANG -> !asBool(evalExpr(expr.expr, env, self, ownerClass))
                TokenKind.MINUS -> {
                    val v = evalExpr(expr.expr, env, self, ownerClass)
                    if (v is Double) -v else -asInt(v)
                }
                TokenKind.PLUS -> evalExpr(expr.expr, env, self, ownerClass)
                TokenKind.PLUS_PLUS -> {
                    val updated = asInt(evalExpr(expr.expr, env, self, ownerClass)) + 1
                    writeTarget(expr.expr, updated, env, self, ownerClass, expr.line)
                    updated
                }
                TokenKind.MINUS_MINUS -> {
                    val updated = asInt(evalExpr(expr.expr, env, self, ownerClass)) - 1
                    writeTarget(expr.expr, updated, env, self, ownerClass, expr.line)
                    updated
                }
                else -> null
            }
        }

        private fun evalPostfix(expr: PostfixExpr, env: Env, self: JavaInstance?, ownerClass: String?): Any? {
            val old = asInt(evalExpr(expr.target, env, self, ownerClass))
            val next = if (expr.op == TokenKind.PLUS_PLUS) old + 1 else old - 1
            writeTarget(expr.target, next, env, self, ownerClass, expr.line)
            return old
        }

        private fun evalBinary(expr: BinaryExpr, env: Env, self: JavaInstance?, ownerClass: String?): Any? {
            if (expr.op == TokenKind.AMP_AMP) {
                return asBool(evalExpr(expr.left, env, self, ownerClass)) &&
                    asBool(evalExpr(expr.right, env, self, ownerClass))
            }
            if (expr.op == TokenKind.PIPE_PIPE) {
                return asBool(evalExpr(expr.left, env, self, ownerClass)) ||
                    asBool(evalExpr(expr.right, env, self, ownerClass))
            }
            val l = evalExpr(expr.left, env, self, ownerClass)
            val r = evalExpr(expr.right, env, self, ownerClass)
            return when (expr.op) {
                TokenKind.PLUS -> applyPlus(l, r)
                TokenKind.MINUS, TokenKind.STAR, TokenKind.SLASH, TokenKind.PERCENT -> applyNumOp(l, r, expr.op)
                TokenKind.EQ_EQ -> valuesEqual(l, r)
                TokenKind.BANG_EQ -> !valuesEqual(l, r)
                TokenKind.LT -> asDouble(l) < asDouble(r)
                TokenKind.LT_EQ -> asDouble(l) <= asDouble(r)
                TokenKind.GT -> asDouble(l) > asDouble(r)
                TokenKind.GT_EQ -> asDouble(l) >= asDouble(r)
                else -> null
            }
        }

        private fun applyPlus(l: Any?, r: Any?): Any {
            return if (l is String || r is String) {
                valueToString(l) + valueToString(r)
            } else if (l is Double || r is Double) {
                asDouble(l) + asDouble(r)
            } else {
                asInt(l) + asInt(r)
            }
        }

        private fun applyNumOp(l: Any?, r: Any?, op: TokenKind): Any {
            val isFloat = l is Double || r is Double
            if (isFloat) {
                val a = asDouble(l)
                val b = asDouble(r)
                return when (op) {
                    TokenKind.MINUS -> a - b
                    TokenKind.STAR -> a * b
                    TokenKind.SLASH -> a / b
                    TokenKind.PERCENT -> a % b
                    else -> 0.0
                }
            }
            val a = asInt(l)
            val b = asInt(r)
            if ((op == TokenKind.SLASH || op == TokenKind.PERCENT) && b == 0) {
                throw ArenaRuntimeException("ArithmeticException: / by zero")
            }
            return when (op) {
                TokenKind.MINUS -> a - b
                TokenKind.STAR -> a * b
                TokenKind.SLASH -> a / b
                TokenKind.PERCENT -> a % b
                else -> 0
            }
        }

        private fun allocateArray(dims: List<Int>, elemType: String): MutableList<Any?> {
            val size = dims.firstOrNull()?.coerceAtLeast(0) ?: 0
            if (dims.size == 1) {
                return MutableList(size) { defaultForType(elemType) }
            }
            val rest = dims.drop(1)
            return MutableList(size) { allocateArray(rest, elemType) }
        }

        private fun defaultForType(type: String): Any? = when {
            type.endsWith("[]") -> mutableListOf<Any?>()
            type == "int" -> 0
            type == "double" || type == "float" -> 0.0
            type == "boolean" -> false
            type == "char" -> '\u0000'
            else -> null
        }

        private fun asInt(v: Any?): Int = when (v) {
            is Int -> v
            is Number -> v.toInt()
            is Char -> v.code
            is Boolean -> if (v) 1 else 0
            else -> 0
        }

        private fun asDouble(v: Any?): Double = when (v) {
            is Double -> v
            is Number -> v.toDouble()
            is Char -> v.code.toDouble()
            else -> 0.0
        }

        private fun asBool(v: Any?): Boolean = when (v) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            else -> v != null
        }

        private fun valuesEqual(a: Any?, b: Any?): Boolean {
            if (a is Number && b is Number) return a.toDouble() == b.toDouble()
            return a == b
        }

        private fun valueToString(v: Any?): String = when (v) {
            null -> "null"
            is Double -> if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
            else -> v.toString()
        }
    }
    // endregion

    private val PRIMITIVE_TYPES = setOf("int", "double", "float", "long", "short", "byte", "char", "boolean", "void")

    private class ArenaCompileException(message: String) : RuntimeException(message)
}
