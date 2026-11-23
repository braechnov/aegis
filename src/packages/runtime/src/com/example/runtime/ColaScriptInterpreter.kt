package com.example.runtime

/**
 * Lightweight AST-based interpreter for COLA / JS scratchpad scripts,
 * META II generated COLA-DSL code, and live Inspector method swizzling expressions.
 */
class ColaScriptInterpreter(
    private val runtime: ColaRuntime,
    private val onLog: (String) -> Unit = {},
) {
    private enum class TokenType {
        IDENT, NUMBER, STRING, SYMBOL, EOF
    }

    private data class Token(
        val type: TokenType,
        val text: String,
        val start: Int,
        val end: Int,
    )

    private class ReturnSignal(val value: Any?) : Throwable()

    private class Env(val parent: Env? = null) {
        private val values = linkedMapOf<String, Any?>()

        fun define(name: String, value: Any?) {
            values[name] = value
        }

        fun get(name: String): Any? {
            if (values.containsKey(name)) return values[name]
            if (parent != null) return parent.get(name)
            throw IllegalStateException("Undefined variable: $name")
        }

        fun assign(name: String, value: Any?) {
            if (values.containsKey(name)) {
                values[name] = value
                return
            }
            if (parent != null) {
                parent.assign(name, value)
                return
            }
            values[name] = value
        }
    }

    private sealed interface Stmt
    private class BlockStmt(val stmts: List<Stmt>) : Stmt
    private class VarDeclStmt(val name: String, val init: Expr?) : Stmt
    private class ExprStmt(val expr: Expr) : Stmt
    private class ReturnStmt(val expr: Expr?) : Stmt
    private class IfStmt(val cond: Expr, val thenBranch: Stmt, val elseBranch: Stmt?) : Stmt
    private class ForStmt(val init: Stmt?, val cond: Expr?, val update: Expr?, val body: Stmt) : Stmt
    private class WhileStmt(val cond: Expr, val body: Stmt) : Stmt

    private sealed interface Expr
    private class LiteralExpr(val value: Any?) : Expr
    private class IdentExpr(val name: String) : Expr
    private class AssignExpr(val name: String, val value: Expr) : Expr
    private class PostfixExpr(val name: String, val op: String) : Expr
    private class UnaryExpr(val op: String, val right: Expr) : Expr
    private class BinaryExpr(val left: Expr, val op: String, val right: Expr) : Expr
    private class MemberExpr(val target: Expr, val prop: String) : Expr
    private class CallExpr(val callee: Expr, val args: List<Expr>) : Expr
    private class LambdaExpr(val params: List<String>, val body: Stmt, val source: String) : Expr

    private fun interface CallableValue {
        fun call(args: List<Any?>): Any?
    }

    private val globalEnv = Env().apply {
        define("runtime", RuntimeBridge())
        define("ObjectVt", runtime.objectVt)
        define("VTableVt", runtime.vtableVt)
        define("null", null)
        define("undefined", null)
        define("true", true)
        define("false", false)
        define("log", CallableValue { args ->
            val msg = args.joinToString(" ") { formatOutput(it) }
            onLog(msg)
            null
        })
    }

    private inner class RuntimeBridge {
        val objectVt: ColaObject get() = runtime.objectVt
        val vtableVt: ColaObject get() = runtime.vtableVt
        val epoch: Int get() = runtime.epoch

        fun delegated(parent: Any?, label: Any? = null): ColaObject =
            runtime.delegated(parent as? ColaObject, label?.toString())

        fun allocate(vt: Any?, label: Any? = null): ColaObject =
            runtime.allocate(vt as ColaObject, label?.toString())

        fun addMethod(vt: Any?, selector: Any?, fnArg: Any?): ColaObject {
            val targetVt = vt as? ColaObject
                ?: throw IllegalArgumentException("addMethod() requires a vtable")
            val sel = selector?.toString()
                ?: throw IllegalArgumentException("addMethod() requires a selector")
            val entry = when (fnArg) {
                is MethodEntry -> fnArg
                is String -> compileMethodEntry(fnArg)
                else -> throw IllegalArgumentException("addMethod() requires a function or lambda string")
            }
            return runtime.addMethod(targetVt, sel, entry.source, entry.fn)
        }

        fun setParent(vt: Any?, parent: Any?) {
            runtime.setParent(vt as ColaObject, parent as? ColaObject)
        }

        fun getSlot(obj: Any?, key: Any?): Any? =
            runtime.getSlot(obj as ColaObject, key?.toString() ?: "")

        fun setSlot(obj: Any?, key: Any?, value: Any?): Any? =
            runtime.setSlot(obj as ColaObject, key?.toString() ?: "", value)

        fun send(obj: Any?, selector: Any?, vararg args: Any?): Any? =
            runtime.send(obj as ColaObject, selector?.toString() ?: "", *args)

        fun sendSuper(self: Any?, definingVt: Any?, selector: Any?, vararg args: Any?): Any? =
            runtime.sendSuper(
                self as ColaObject,
                definingVt as ColaObject,
                selector?.toString() ?: "",
                *args,
            )

        fun createSendSite(selector: Any?): CallableValue {
            val site = runtime.createSendSite(selector?.toString() ?: "")
            return CallableValue { args ->
                val recv = args.firstOrNull() as? ColaObject
                    ?: throw IllegalArgumentException("SendSite call requires receiver ColaObject")
                val rest = if (args.size > 1) args.drop(1).toTypedArray() else emptyArray()
                site(recv, rest)
            }
        }

        fun createPicSendSite(selector: Any?, maxDegree: Any? = 4): CallableValue {
            val deg = (maxDegree as? Number)?.toInt() ?: 4
            val site = runtime.createPicSendSite(selector?.toString() ?: "", deg)
            return CallableValue { args ->
                val recv = args.firstOrNull() as? ColaObject
                    ?: throw IllegalArgumentException("PIC SendSite call requires receiver ColaObject")
                val rest = if (args.size > 1) args.drop(1).toTypedArray() else emptyArray()
                site(recv, rest)
            }
        }

        fun setObjectLabel(obj: Any?, label: Any?) {
            runtime.setObjectLabel(obj as ColaObject, label?.toString() ?: "")
        }
    }

    fun execute(source: String): Any? {
        val tokens = tokenize(source)
        val parser = Parser(source, tokens)
        val stmts = parser.parseProgram()
        var last: Any? = null
        for (stmt in stmts) {
            last = execStmt(stmt, globalEnv)
        }
        return last
    }

    fun compileMethodEntry(source: String): MethodEntry {
        val trimmed = source.trim()
        val tokens = tokenize(trimmed)
        val parser = Parser(trimmed, tokens)
        val expr = parser.parseSingleExpression()
        if (expr !is LambdaExpr) {
            throw IllegalArgumentException("Method body must be an arrow function, e.g. (self) => ...")
        }
        return makeMethodEntry(expr, globalEnv)
    }

    private fun makeMethodEntry(lambda: LambdaExpr, closureEnv: Env): MethodEntry {
        val fn: ColaMethodFn = { self, args ->
            val callEnv = Env(closureEnv)
            if (lambda.params.isNotEmpty()) {
                callEnv.define(lambda.params[0], self)
            }
            for (i in 1 until lambda.params.size) {
                callEnv.define(lambda.params[i], args.getOrNull(i - 1))
            }
            try {
                execStmt(lambda.body, callEnv)
            } catch (ret: ReturnSignal) {
                ret.value
            }
        }
        return MethodEntry(lambda.source, fn)
    }

    private fun execStmt(stmt: Stmt, env: Env): Any? = when (stmt) {
        is BlockStmt -> {
            val inner = Env(env)
            var res: Any? = null
            for (s in stmt.stmts) {
                res = execStmt(s, inner)
            }
            res
        }
        is VarDeclStmt -> {
            val v = stmt.init?.let { evalExpr(it, env) }
            env.define(stmt.name, v)
            v
        }
        is ExprStmt -> evalExpr(stmt.expr, env)
        is ReturnStmt -> throw ReturnSignal(stmt.expr?.let { evalExpr(it, env) })
        is IfStmt -> {
            if (isTruthy(evalExpr(stmt.cond, env))) {
                execStmt(stmt.thenBranch, env)
            } else if (stmt.elseBranch != null) {
                execStmt(stmt.elseBranch, env)
            } else null
        }
        is WhileStmt -> {
            var res: Any? = null
            var guard = 0
            while (isTruthy(evalExpr(stmt.cond, env))) {
                if (++guard > 10_000) throw IllegalStateException("Loop iteration limit exceeded")
                res = execStmt(stmt.body, env)
            }
            res
        }
        is ForStmt -> {
            val loopEnv = Env(env)
            stmt.init?.let { execStmt(it, loopEnv) }
            var res: Any? = null
            var guard = 0
            while (stmt.cond == null || isTruthy(evalExpr(stmt.cond, loopEnv))) {
                if (++guard > 10_000) throw IllegalStateException("Loop iteration limit exceeded")
                res = execStmt(stmt.body, loopEnv)
                stmt.update?.let { evalExpr(it, loopEnv) }
            }
            res
        }
    }

    private fun evalExpr(expr: Expr, env: Env): Any? = when (expr) {
        is LiteralExpr -> expr.value
        is IdentExpr -> env.get(expr.name)
        is AssignExpr -> {
            val v = evalExpr(expr.value, env)
            env.assign(expr.name, v)
            v
        }
        is PostfixExpr -> {
            val cur = (env.get(expr.name) as? Number)?.toDouble() ?: 0.0
            val next = if (expr.op == "++") cur + 1.0 else cur - 1.0
            env.assign(expr.name, next)
            cur
        }
        is UnaryExpr -> {
            val r = evalExpr(expr.right, env)
            when (expr.op) {
                "!" -> !isTruthy(r)
                "-" -> -((r as Number).toDouble())
                "+" -> (r as Number).toDouble()
                else -> throw IllegalStateException("Unknown unary op: ${expr.op}")
            }
        }
        is BinaryExpr -> {
            if (expr.op == "&&") {
                val l = evalExpr(expr.left, env)
                if (!isTruthy(l)) l else evalExpr(expr.right, env)
            } else if (expr.op == "||") {
                val l = evalExpr(expr.left, env)
                if (isTruthy(l)) l else evalExpr(expr.right, env)
            } else {
                val l = evalExpr(expr.left, env)
                val r = evalExpr(expr.right, env)
                evalBinary(l, expr.op, r)
            }
        }
        is MemberExpr -> evalMember(evalExpr(expr.target, env), expr.prop)
        is LambdaExpr -> makeMethodEntry(expr, env)
        is CallExpr -> evalCall(expr, env)
    }

    private fun evalMember(target: Any?, prop: String): Any? {
        if (target is RuntimeBridge) {
            return when (prop) {
                "objectVt" -> target.objectVt
                "vtableVt" -> target.vtableVt
                "epoch" -> target.epoch
                "delegated" -> CallableValue { args -> target.delegated(args.getOrNull(0), args.getOrNull(1)) }
                "allocate" -> CallableValue { args -> target.allocate(args.getOrNull(0), args.getOrNull(1)) }
                "addMethod" -> CallableValue { args -> target.addMethod(args.getOrNull(0), args.getOrNull(1), args.getOrNull(2)) }
                "setParent" -> CallableValue { args -> target.setParent(args.getOrNull(0), args.getOrNull(1)); null }
                "getSlot" -> CallableValue { args -> target.getSlot(args.getOrNull(0), args.getOrNull(1)) }
                "setSlot" -> CallableValue { args -> target.setSlot(args.getOrNull(0), args.getOrNull(1), args.getOrNull(2)) }
                "send" -> CallableValue { args ->
                    val rest = if (args.size > 2) args.drop(2).toTypedArray() else emptyArray()
                    target.send(args.getOrNull(0), args.getOrNull(1), *rest)
                }
                "sendSuper" -> CallableValue { args ->
                    val rest = if (args.size > 3) args.drop(3).toTypedArray() else emptyArray()
                    target.sendSuper(args.getOrNull(0), args.getOrNull(1), args.getOrNull(2), *rest)
                }
                "createSendSite" -> CallableValue { args -> target.createSendSite(args.getOrNull(0)) }
                "createPicSendSite" -> CallableValue { args -> target.createPicSendSite(args.getOrNull(0), args.getOrNull(1) ?: 4) }
                "setObjectLabel" -> CallableValue { args -> target.setObjectLabel(args.getOrNull(0), args.getOrNull(1)); null }
                else -> throw IllegalArgumentException("Unknown runtime member: $prop")
            }
        }
        throw IllegalArgumentException("Cannot access property .$prop on $target")
    }

    private fun evalCall(expr: CallExpr, env: Env): Any? {
        val callee = evalExpr(expr.callee, env)
        val args = expr.args.map { evalExpr(it, env) }
        return when (callee) {
            is CallableValue -> callee.call(args)
            is ColaObject -> {
                val selector = args.firstOrNull()?.toString()
                    ?: throw IllegalArgumentException("ColaObject call requires selector string")
                val rest = if (args.size > 1) args.drop(1).toTypedArray() else emptyArray()
                callee(selector, *rest)
            }
            is MethodEntry -> {
                val self = args.firstOrNull() as? ColaObject
                    ?: throw IllegalArgumentException("Method invocation requires ColaObject receiver")
                val rest = if (args.size > 1) args.drop(1).toTypedArray() else emptyArray()
                callee.fn(self, rest)
            }
            else -> throw IllegalStateException("Target is not callable: $callee")
        }
    }

    private fun evalBinary(l: Any?, op: String, r: Any?): Any? {
        return when (op) {
            "+" -> if (l is String || r is String) "${formatOutput(l)}${formatOutput(r)}"
            else (l as Number).toDouble() + (r as Number).toDouble()
            "-" -> (l as Number).toDouble() - (r as Number).toDouble()
            "*" -> (l as Number).toDouble() * (r as Number).toDouble()
            "/" -> (l as Number).toDouble() / (r as Number).toDouble()
            "%" -> (l as Number).toDouble() % (r as Number).toDouble()
            "<" -> (l as Number).toDouble() < (r as Number).toDouble()
            "<=" -> (l as Number).toDouble() <= (r as Number).toDouble()
            ">" -> (l as Number).toDouble() > (r as Number).toDouble()
            ">=" -> (l as Number).toDouble() >= (r as Number).toDouble()
            "==", "===" -> l == r
            "!=", "!==" -> l != r
            else -> throw IllegalStateException("Unsupported operator: $op")
        }
    }

    private fun isTruthy(v: Any?): Boolean = when (v) {
        null -> false
        is Boolean -> v
        is Number -> v.toDouble() != 0.0
        is String -> v.isNotEmpty()
        else -> true
    }

    private fun formatOutput(v: Any?): String = when (v) {
        null -> "undefined"
        is Double -> if (v % 1.0 == 0.0 && v >= Int.MIN_VALUE && v <= Int.MAX_VALUE) v.toLong().toString() else v.toString()
        is ColaObject -> runtime.send(v, "toString")?.toString() ?: runtime.getObjectLabel(v)
        else -> v.toString()
    }

    private fun tokenize(src: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val n = src.length
        val twoCharOps = setOf("=>", "==", "!=", "<=", ">=", "&&", "||", "++", "--")
        val threeCharOps = setOf("===", "!==")

        while (i < n) {
            val c = src[i]
            if (c.isWhitespace()) {
                i++
                continue
            }
            if (c == '/' && i + 1 < n && src[i + 1] == '/') {
                i += 2
                while (i < n && src[i] != '\n') i++
                continue
            }
            if (c == '/' && i + 1 < n && src[i + 1] == '*') {
                i += 2
                while (i + 1 < n && !(src[i] == '*' && src[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(n)
                continue
            }
            if (c == '\'' || c == '"' || c == '`') {
                val quote = c
                val start = i
                i++
                val sb = StringBuilder()
                while (i < n && src[i] != quote) {
                    if (src[i] == '\\' && i + 1 < n) {
                        i++
                        when (src[i]) {
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            else -> sb.append(src[i])
                        }
                    } else {
                        sb.append(src[i])
                    }
                    i++
                }
                if (i >= n) throw IllegalArgumentException("Unterminated string literal at offset $start")
                i++
                tokens.add(Token(TokenType.STRING, sb.toString(), start, i))
                continue
            }
            if (c.isDigit()) {
                val start = i
                while (i < n && (src[i].isDigit() || src[i] == '.')) i++
                tokens.add(Token(TokenType.NUMBER, src.substring(start, i), start, i))
                continue
            }
            if (c.isLetter() || c == '_' || c == '$') {
                val start = i
                while (i < n && (src[i].isLetterOrDigit() || src[i] == '_' || src[i] == '$')) i++
                tokens.add(Token(TokenType.IDENT, src.substring(start, i), start, i))
                continue
            }
            if (i + 3 <= n && src.substring(i, i + 3) in threeCharOps) {
                tokens.add(Token(TokenType.SYMBOL, src.substring(i, i + 3), i, i + 3))
                i += 3
                continue
            }
            if (i + 2 <= n && src.substring(i, i + 2) in twoCharOps) {
                tokens.add(Token(TokenType.SYMBOL, src.substring(i, i + 2), i, i + 2))
                i += 2
                continue
            }
            tokens.add(Token(TokenType.SYMBOL, c.toString(), i, i + 1))
            i++
        }
        tokens.add(Token(TokenType.EOF, "", n, n))
        return tokens
    }

    private inner class Parser(
        private val source: String,
        private val tokens: List<Token>,
    ) {
        private var pos = 0

        private fun peek(offset: Int = 0): Token =
            tokens[(pos + offset).coerceAtMost(tokens.lastIndex)]

        private fun advance(): Token {
            val t = peek()
            if (pos < tokens.lastIndex) pos++
            return t
        }

        private fun matchSymbol(sym: String): Boolean {
            if (peek().type == TokenType.SYMBOL && peek().text == sym) {
                advance()
                return true
            }
            return false
        }

        private fun matchKeyword(kw: String): Boolean {
            if (peek().type == TokenType.IDENT && peek().text == kw) {
                advance()
                return true
            }
            return false
        }

        private fun expectSymbol(sym: String) {
            if (!matchSymbol(sym)) {
                throw IllegalArgumentException("Expected '$sym' near '${peek().text}'")
            }
        }

        fun parseProgram(): List<Stmt> {
            val out = mutableListOf<Stmt>()
            while (peek().type != TokenType.EOF) {
                if (matchSymbol(";")) continue
                out.add(parseStmt())
            }
            return out
        }

        fun parseSingleExpression(): Expr = parseExpr()

        private fun parseStmt(): Stmt {
            if (matchSymbol("{")) return parseBlock()
            if (matchKeyword("const") || matchKeyword("let") || matchKeyword("var")) {
                val name = advance().text
                val init = if (matchSymbol("=")) parseExpr() else null
                matchSymbol(";")
                return VarDeclStmt(name, init)
            }
            if (matchKeyword("return")) {
                val expr = if (peek().text == ";" || peek().text == "}") null else parseExpr()
                matchSymbol(";")
                return ReturnStmt(expr)
            }
            if (matchKeyword("if")) {
                expectSymbol("(")
                val cond = parseExpr()
                expectSymbol(")")
                val thenB = parseStmt()
                val elseB = if (matchKeyword("else")) parseStmt() else null
                return IfStmt(cond, thenB, elseB)
            }
            if (matchKeyword("while")) {
                expectSymbol("(")
                val cond = parseExpr()
                expectSymbol(")")
                return WhileStmt(cond, parseStmt())
            }
            if (matchKeyword("for")) {
                expectSymbol("(")
                val init = if (matchSymbol(";")) null else parseStmt()
                val cond = if (peek().text == ";") null else parseExpr()
                expectSymbol(";")
                val update = if (peek().text == ")") null else parseExpr()
                expectSymbol(")")
                return ForStmt(init, cond, update, parseStmt())
            }
            val expr = parseExpr()
            matchSymbol(";")
            return ExprStmt(expr)
        }

        private fun parseBlock(): BlockStmt {
            val list = mutableListOf<Stmt>()
            while (peek().type != TokenType.EOF && peek().text != "}") {
                if (matchSymbol(";")) continue
                list.add(parseStmt())
            }
            expectSymbol("}")
            return BlockStmt(list)
        }

        private fun parseExpr(): Expr = parseAssign()

        private fun parseAssign(): Expr {
            val left = parseOr()
            if (matchSymbol("=")) {
                val value = parseAssign()
                if (left is IdentExpr) return AssignExpr(left.name, value)
                throw IllegalArgumentException("Invalid assignment target")
            }
            return left
        }

        private fun parseOr(): Expr {
            var left = parseAnd()
            while (matchSymbol("||")) left = BinaryExpr(left, "||", parseAnd())
            return left
        }

        private fun parseAnd(): Expr {
            var left = parseEquality()
            while (matchSymbol("&&")) left = BinaryExpr(left, "&&", parseEquality())
            return left
        }

        private fun parseEquality(): Expr {
            var left = parseComparison()
            while (peek().text in setOf("==", "===", "!=", "!==")) {
                val op = advance().text
                left = BinaryExpr(left, op, parseComparison())
            }
            return left
        }

        private fun parseComparison(): Expr {
            var left = parseAdd()
            while (peek().text in setOf("<", "<=", ">", ">=")) {
                val op = advance().text
                left = BinaryExpr(left, op, parseAdd())
            }
            return left
        }

        private fun parseAdd(): Expr {
            var left = parseMul()
            while (peek().text == "+" || peek().text == "-") {
                val op = advance().text
                left = BinaryExpr(left, op, parseMul())
            }
            return left
        }

        private fun parseMul(): Expr {
            var left = parseUnary()
            while (peek().text == "*" || peek().text == "/" || peek().text == "%") {
                val op = advance().text
                left = BinaryExpr(left, op, parseUnary())
            }
            return left
        }

        private fun parseUnary(): Expr {
            if (peek().text == "!" || peek().text == "-" || peek().text == "+") {
                val op = advance().text
                return UnaryExpr(op, parseUnary())
            }
            return parseCallOrMember()
        }

        private fun parseCallOrMember(): Expr {
            var expr = parsePrimary()
            while (true) {
                expr = when {
                    matchSymbol(".") -> {
                        val prop = advance().text
                        MemberExpr(expr, prop)
                    }
                    matchSymbol("(") -> {
                        val args = mutableListOf<Expr>()
                        if (!matchSymbol(")")) {
                            do {
                                args.add(parseExpr())
                            } while (matchSymbol(","))
                            expectSymbol(")")
                        }
                        CallExpr(expr, args)
                    }
                    peek().text == "++" || peek().text == "--" -> {
                        val op = advance().text
                        if (expr !is IdentExpr) throw IllegalArgumentException("Invalid postfix target")
                        PostfixExpr(expr.name, op)
                    }
                    else -> return expr
                }
            }
        }

        private fun parsePrimary(): Expr {
            // Arrow function starting with '(' params ')' '=>'
            if (isArrowFunctionStart()) {
                return parseArrowFunction()
            }
            // Single-param arrow function: ident '=>'
            if (peek().type == TokenType.IDENT && peek(1).text == "=>") {
                val startOffset = peek().start
                val param = advance().text
                expectSymbol("=>")
                return parseLambdaBody(listOf(param), startOffset)
            }

            val tok = advance()
            return when (tok.type) {
                TokenType.NUMBER -> LiteralExpr(tok.text.toDouble())
                TokenType.STRING -> LiteralExpr(tok.text)
                TokenType.IDENT -> IdentExpr(tok.text)
                TokenType.SYMBOL -> {
                    if (tok.text == "(") {
                        val inner = parseExpr()
                        expectSymbol(")")
                        inner
                    } else {
                        throw IllegalArgumentException("Unexpected token '${tok.text}'")
                    }
                }
                TokenType.EOF -> throw IllegalArgumentException("Unexpected end of input")
            }
        }

        private fun isArrowFunctionStart(): Boolean {
            if (peek().text != "(") return false
            var idx = 1
            while (true) {
                val t = peek(idx)
                if (t.type == TokenType.EOF) return false
                if (t.text == ")") {
                    return peek(idx + 1).text == "=>"
                }
                if (t.type != TokenType.IDENT && t.text != ",") return false
                idx++
            }
        }

        private fun parseArrowFunction(): LambdaExpr {
            val startOffset = peek().start
            expectSymbol("(")
            val params = mutableListOf<String>()
            if (!matchSymbol(")")) {
                do {
                    val p = advance()
                    if (p.type != TokenType.IDENT) {
                        throw IllegalArgumentException("Expected parameter name, got '${p.text}'")
                    }
                    params.add(p.text)
                } while (matchSymbol(","))
                expectSymbol(")")
            }
            expectSymbol("=>")
            return parseLambdaBody(params, startOffset)
        }

        private fun parseLambdaBody(params: List<String>, startOffset: Int): LambdaExpr {
            val body: Stmt
            val endOffset: Int
            if (matchSymbol("{")) {
                body = parseBlock()
                endOffset = tokens[(pos - 1).coerceAtLeast(0)].end
            } else {
                val expr = parseExpr()
                body = ReturnStmt(expr)
                endOffset = tokens[(pos - 1).coerceAtLeast(0)].end
            }
            val rawSrc = source.substring(
                startOffset.coerceIn(0, source.length),
                endOffset.coerceIn(0, source.length),
            ).trim()
            return LambdaExpr(params, body, rawSrc)
        }
    }
}
