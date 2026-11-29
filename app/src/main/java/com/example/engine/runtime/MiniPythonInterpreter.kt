package com.example.engine.runtime

object MiniPythonInterpreter {

    data class ExecutionResult(
        val outputLines: List<String>,
        val error: String? = null
    )

    fun execute(source: String): ExecutionResult {
        val output = mutableListOf<String>()
        val globals = mutableMapOf<String, Any?>()
        val functions = mutableMapOf<String, PyFunction>()

        return try {
            val lines = source.lines()
            executeBlock(lines, 0, 0, globals, functions, output)
            ExecutionResult(outputLines = output)
        } catch (e: Exception) {
            ExecutionResult(outputLines = output, error = e.message ?: "Python execution error")
        }
    }

    private data class PyFunction(val params: List<String>, val bodyLines: List<String>)

    private fun executeBlock(
        lines: List<String>,
        startIdx: Int,
        baseIndent: Int,
        env: MutableMap<String, Any?>,
        functions: MutableMap<String, PyFunction>,
        output: MutableList<String>,
        maxSteps: Int = 5000
    ): Pair<Int, Any?> {
        var i = startIdx
        var steps = 0
        while (i < lines.size) {
            if (++steps > maxSteps) throw IllegalStateException("Execution timeout: exceeded $maxSteps steps")
            val raw = lines[i]
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                i++
                continue
            }
            val indent = raw.takeWhile { it == ' ' }.length
            if (indent < baseIndent) break

            when {
                trimmed.startsWith("def ") && trimmed.endsWith(":") -> {
                    val header = trimmed.removePrefix("def ").removeSuffix(":").trim()
                    val name = header.substringBefore("(").trim()
                    val params = header.substringAfter("(", "").substringBefore(")")
                        .split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val bodyStart = i + 1
                    val bodyIndent = lines.drop(bodyStart).firstOrNull { it.trim().isNotEmpty() }
                        ?.takeWhile { it == ' ' }?.length ?: (indent + 4)
                    val body = mutableListOf<String>()
                    var j = bodyStart
                    while (j < lines.size) {
                        val bRaw = lines[j]
                        if (bRaw.trim().isNotEmpty() && bRaw.takeWhile { it == ' ' }.length < bodyIndent) break
                        body.add(bRaw)
                        j++
                    }
                    functions[name] = PyFunction(params, body)
                    i = j
                    continue
                }

                trimmed.startsWith("return ") -> {
                    val v = evalExpr(trimmed.removePrefix("return ").trim(), env, functions, output)
                    return lines.size to v
                }

                trimmed.startsWith("for ") && trimmed.endsWith(":") -> {
                    val header = trimmed.removePrefix("for ").removeSuffix(":").trim()
                    val varName = header.substringBefore(" in ").trim()
                    val iterExpr = header.substringAfter(" in ").trim()
                    val iterable = evalExpr(iterExpr, env, functions, output) as? Iterable<*>
                        ?: throw IllegalArgumentException("Object is not iterable: $iterExpr")
                    val bodyStart = i + 1
                    val bodyIndent = lines.drop(bodyStart).firstOrNull { it.trim().isNotEmpty() }
                        ?.takeWhile { it == ' ' }?.length ?: (indent + 4)
                    var nextAfterBlock = bodyStart
                    while (nextAfterBlock < lines.size) {
                        val bRaw = lines[nextAfterBlock]
                        if (bRaw.trim().isNotEmpty() && bRaw.takeWhile { it == ' ' }.length < bodyIndent) break
                        nextAfterBlock++
                    }
                    for (item in iterable) {
                        env[varName] = item
                        val (_, ret) = executeBlock(lines.subList(0, nextAfterBlock), bodyStart, bodyIndent, env, functions, output)
                        if (ret != null) return lines.size to ret
                    }
                    i = nextAfterBlock
                    continue
                }

                trimmed.startsWith("if ") && trimmed.endsWith(":") -> {
                    val condExpr = trimmed.removePrefix("if ").removeSuffix(":").trim()
                    val cond = isTruthy(evalExpr(condExpr, env, functions, output))
                    val bodyStart = i + 1
                    val bodyIndent = lines.drop(bodyStart).firstOrNull { it.trim().isNotEmpty() }
                        ?.takeWhile { it == ' ' }?.length ?: (indent + 4)
                    var nextAfterIf = bodyStart
                    while (nextAfterIf < lines.size) {
                        val bRaw = lines[nextAfterIf]
                        if (bRaw.trim().isNotEmpty() && bRaw.takeWhile { it == ' ' }.length < bodyIndent) break
                        nextAfterIf++
                    }
                    if (cond) {
                        val (_, ret) = executeBlock(lines.subList(0, nextAfterIf), bodyStart, bodyIndent, env, functions, output)
                        if (ret != null) return lines.size to ret
                    }
                    i = nextAfterIf
                    continue
                }

                trimmed.startsWith("print(") && trimmed.endsWith(")") -> {
                    val inner = trimmed.removePrefix("print(").removeSuffix(")")
                    val args = splitArgs(inner).map { evalExpr(it, env, functions, output) }
                    output.add(args.joinToString(" ") { formatValue(it) })
                }

                trimmed.contains("=") && !trimmed.contains("==") && !trimmed.contains("!=") -> {
                    val target = trimmed.substringBefore("=").trim()
                    val expr = trimmed.substringAfter("=").trim()
                    env[target] = evalExpr(expr, env, functions, output)
                }

                else -> {
                    evalExpr(trimmed, env, functions, output)
                }
            }
            i++
        }
        return i to null
    }

    private fun evalExpr(
        exprRaw: String,
        env: MutableMap<String, Any?>,
        functions: MutableMap<String, PyFunction>,
        output: MutableList<String>
    ): Any? {
        val expr = exprRaw.trim()
        if (expr.isEmpty()) return null
        if ((expr.startsWith("\"") && expr.endsWith("\"")) || (expr.startsWith("'") && expr.endsWith("'"))) {
            return expr.substring(1, expr.length - 1)
        }
        if (expr == "True") return true
        if (expr == "False") return false
        if (expr == "None") return null
        expr.toIntOrNull()?.let { return it }
        expr.toDoubleOrNull()?.let { return it }

        if (expr.startsWith("[") && expr.endsWith("]")) {
            val inner = expr.substring(1, expr.length - 1).trim()
            if (inner.isEmpty()) return mutableListOf<Any?>()
            return splitArgs(inner).map { evalExpr(it, env, functions, output) }.toMutableList()
        }

        // Method call like seq.append(x)
        val methodMatch = Regex("""^([A-Za-z_][A-Za-z0-9_]*)\.append\((.+)\)$""").matchEntire(expr)
        if (methodMatch != null) {
            val listObj = env[methodMatch.groupValues[1]] as? MutableList<Any?>
                ?: throw IllegalArgumentException("Expected list for append()")
            listObj.add(evalExpr(methodMatch.groupValues[2], env, functions, output))
            return null
        }

        // Function call
        val callMatch = Regex("""^([A-Za-z_][A-Za-z0-9_]*)\((.*)\)$""").matchEntire(expr)
        if (callMatch != null) {
            val fname = callMatch.groupValues[1]
            val args = splitArgs(callMatch.groupValues[2]).map { evalExpr(it, env, functions, output) }
            when (fname) {
                "range" -> {
                    return when (args.size) {
                        1 -> (0 until (args[0] as Number).toInt()).toList()
                        2 -> ((args[0] as Number).toInt() until (args[1] as Number).toInt()).toList()
                        else -> emptyList<Int>()
                    }
                }
                "len" -> {
                    return when (val v = args.firstOrNull()) {
                        is Collection<*> -> v.size
                        is String -> v.length
                        else -> 0
                    }
                }
                "str" -> return formatValue(args.firstOrNull())
                "int" -> return (args.firstOrNull() as? Number)?.toInt() ?: args.firstOrNull()?.toString()?.toIntOrNull() ?: 0
                else -> {
                    val fn = functions[fname] ?: throw IllegalArgumentException("Undefined function '$fname'")
                    val localEnv = env.toMutableMap()
                    fn.params.forEachIndexed { idx, p -> localEnv[p] = args.getOrNull(idx) }
                    val (_, ret) = executeBlock(fn.bodyLines, 0, fn.bodyLines.firstOrNull { it.trim().isNotEmpty() }?.takeWhile { it == ' ' }?.length ?: 4, localEnv, functions, output)
                    return ret
                }
            }
        }

        // Binary operators +, -, *, /, == (must run before indexing so seq[i-1] + seq[i-2] splits cleanly)
        for (op in listOf("==", "+", "-", "*", "/")) {
            val idx = findTopLevelOp(expr, op)
            if (idx > 0) {
                val left = evalExpr(expr.substring(0, idx), env, functions, output)
                val right = evalExpr(expr.substring(idx + op.length), env, functions, output)
                return applyBinary(op, left, right)
            }
        }

        // Indexing like seq[i - 1]
        val idxMatch = Regex("""^([A-Za-z_][A-Za-z0-9_]*)\[(.+)\]$""").matchEntire(expr)
        if (idxMatch != null) {
            val listObj = env[idxMatch.groupValues[1]] as? List<*>
                ?: throw IllegalArgumentException("Cannot index ${idxMatch.groupValues[1]}")
            val idx = (evalExpr(idxMatch.groupValues[2], env, functions, output) as Number).toInt()
            return listObj[idx]
        }

        if (env.containsKey(expr)) return env[expr]
        throw IllegalArgumentException("NameError: '$expr' is not defined")
    }

    private fun findTopLevelOp(expr: String, op: String): Int {
        var depth = 0
        var inStr: Char? = null
        var i = 0
        while (i <= expr.length - op.length) {
            val c = expr[i]
            if (inStr != null) {
                if (c == inStr) inStr = null
            } else {
                when (c) {
                    '"', '\'' -> inStr = c
                    '(', '[' -> depth++
                    ')', ']' -> depth--
                    else -> if (depth == 0 && expr.startsWith(op, i)) return i
                }
            }
            i++
        }
        return -1
    }

    private fun applyBinary(op: String, a: Any?, b: Any?): Any? {
        if (op == "==") return a == b
        if (op == "+" && (a is String || b is String)) return "${formatValue(a)}${formatValue(b)}"
        val na = (a as? Number)?.toDouble() ?: 0.0
        val nb = (b as? Number)?.toDouble() ?: 0.0
        val res = when (op) {
            "+" -> na + nb
            "-" -> na - nb
            "*" -> na * nb
            "/" -> if (nb == 0.0) throw ArithmeticException("Division by zero") else na / nb
            else -> 0.0
        }
        return if (a is Int && b is Int && op != "/") res.toInt() else res
    }

    private fun splitArgs(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var depth = 0
        var inStr: Char? = null
        for (c in raw) {
            if (inStr != null) {
                cur.append(c)
                if (c == inStr) inStr = null
            } else {
                when (c) {
                    '"', '\'' -> { inStr = c; cur.append(c) }
                    '(', '[' -> { depth++; cur.append(c) }
                    ')', ']' -> { depth--; cur.append(c) }
                    ',' -> if (depth == 0) { out.add(cur.toString().trim()); cur.clear() } else cur.append(c)
                    else -> cur.append(c)
                }
            }
        }
        if (cur.isNotBlank()) out.add(cur.toString().trim())
        return out
    }

    private fun isTruthy(v: Any?): Boolean = when (v) {
        null -> false
        is Boolean -> v
        is Number -> v.toDouble() != 0.0
        is String -> v.isNotEmpty()
        is Collection<*> -> v.isNotEmpty()
        else -> true
    }

    private fun formatValue(v: Any?): String = when (v) {
        null -> "None"
        is List<*> -> "[${v.joinToString(", ") { formatValue(it) }}]"
        else -> v.toString()
    }
}
