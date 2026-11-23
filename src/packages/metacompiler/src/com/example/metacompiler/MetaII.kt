package com.example.metacompiler

/**
 * Single assembled META II virtual machine instruction.
 */
data class MetaInstruction(
    val label: String?,
    val op: String,
    val arg: String?,
)

data class CompileResult(
    val success: Boolean,
    val output: String,
    val error: String?,
    val steps: Int,
)

data class TwoStageCompileResult(
    val success: Boolean,
    val output: String,
    val assembly: String,
    val error: String?,
    val steps: Int,
)

/**
 * Classic self-hosting META II grammar written in META II syntax.
 * Compiles any META II grammar into META II VM assembly.
 */
const val SELF_HOSTING_META_II_GRAMMAR = """.SYNTAX PROGRAM

OUT1 = '*1' .OUT('GN1') / '*2' .OUT('GN2') /
       '*'  .OUT('CI')  / .STRING .OUT('CL ' *) ;

OUTPUT = ('.OUT' '(' ${'$'} OUT1 ')' / '.LABEL' .OUT('LB') OUT1) .OUT('OUT') ;

EX3 = .ID .OUT('CLL ' *) /
      .STRING .OUT('TST ' *) /
      '.ID' .OUT('ID') /
      '.NUMBER' .OUT('NUM') /
      '.STRING' .OUT('SR') /
      '(' EX1 ')' /
      '.EMPTY' .OUT('SET') /
      '${'$'}' .LABEL *1 EX3 .OUT('BT ' *1) .OUT('SET') ;

EX2 = (EX3 .OUT('BF ' *1) / OUTPUT)
      ${'$'}(EX3 .OUT('BE') / OUTPUT)
      .LABEL *1 ;

EX1 = EX2 ${'$'}('/' .OUT('BT ' *1) EX2) .LABEL *1 ;

ST = .ID .LABEL * '=' EX1 ';' .OUT('R') ;

PROGRAM = '.SYNTAX' .ID .OUT('ADR ' *) ${'$'} ST '.END' .OUT('END') ;

.END"""

/**
 * Clean single-pass COLA-DSL grammar written in META II.
 * Compiles high-level vtable, method, instance, and send declarations
 * directly into executable COLA runtime script.
 */
const val COLA_DSL_GRAMMAR = """.SYNTAX PROGRAM

ARG = .NUMBER .OUT(', ' *) /
      .STRING .OUT(', ' *) /
      .ID .OUT(', ' *) ;

ARGS = '(' (ARG ${'$'}(',' ARG) / .EMPTY) ')' ;

METHOD = 'method' .ID .OUT('runtime.addMethod(_vt, "' * '", ')
         .STRING .OUT(* ');') ;

VTABLE = 'vtable' .ID .OUT('const ' * 'Vt = runtime.delegated(null, "' * '");')
         .OUT('_vt = ' * 'Vt;')
         ':' .ID .OUT('runtime.setParent(_vt, ' * 'Vt);')
         '[' ${'$'} METHOD ']' ;

INST = 'instance' .ID
       .OUT('let ' * ' = null;')
       .OUT('_instAssign = (vt) => { ' * ' = runtime.allocate(vt, "' * '"); };')
       ':' .ID .OUT('_instAssign(' * 'Vt);') ;

SEND = 'send' .ID .OUT('runtime.send(' * ', ')
       .ID .OUT('"' * '"')
       ARGS .OUT(');') ;

STMT = VTABLE / INST / SEND ;

PROGRAM = '.COLA' .OUT('let _vt = null; let _instAssign = null;') ${'$'} STMT '.END' ;

.END"""

/**
 * Hand-assembled bootstrap META II compiler (fixed-point kernel).
 * Compiles META II grammar text into META II VM assembly.
 */
const val BOOTSTRAP_META_II_ASM = """        ADR PROGRAM
OUT1    TST '*1'
        BF L1
        CL 'GN1'
        OUT
        B L2
L1      TST '*2'
        BF L3
        CL 'GN2'
        OUT
        B L2
L3      TST '*'
        BF L4
        CL 'CI'
        OUT
        B L2
L4      SR
        BF L2
        CL 'CL '
        CI
        OUT
L2      R
OUTPUT  TST '.OUT'
        BF L5
        TST '('
        BE
L6      CLL OUT1
        BT L6
        TST ')'
        BE
        B L7
L5      TST '.LABEL'
        BF L8
        CL 'LB'
        OUT
        CLL OUT1
        BE
L7      CL 'OUT'
        OUT
L8      R
EX3     ID
        BF L9
        CL 'CLL '
        CI
        OUT
        B L10
L9      SR
        BF L11
        CL 'TST '
        CI
        OUT
        B L10
L11     TST '.ID'
        BF L12
        CL 'ID'
        OUT
        B L10
L12     TST '.NUMBER'
        BF L13
        CL 'NUM'
        OUT
        B L10
L13     TST '.STRING'
        BF L14
        CL 'SR'
        OUT
        B L10
L14     TST '('
        BF L15
        CLL EX1
        BE
        TST ')'
        BE
        B L10
L15     TST '.EMPTY'
        BF L16
        CL 'SET'
        OUT
        B L10
L16     TST '${'$'}'
        BF L10
        LB
        GN1
        OUT
        CLL EX3
        BE
        CL 'BT '
        GN1
        OUT
        CL 'SET'
        OUT
L10     R
EX2     CLL EX3
        BF L17
        CL 'BF '
        GN1
        OUT
        B L18
L17     CLL OUTPUT
        BF L19
L18     CLL EX3
        BF L18B
        CL 'BE'
        OUT
        B L18
L18B    CLL OUTPUT
        BT L18
L21     LB
        GN1
        OUT
        SET
L19     R
EX1     CLL EX2
        BF L22
L23     TST '/'
        BF L24
        CL 'BT '
        GN1
        OUT
        CLL EX2
        BE
        B L23
L24     LB
        GN1
        OUT
        SET
L22     R
ST      ID
        BF L25
        LB
        CI
        OUT
        TST '='
        BE
        CLL EX1
        BE
        TST ';'
        BE
        CL 'R'
        OUT
L25     R
PROGRAM TST '.SYNTAX'
        BF L26
        ID
        BE
        CL 'ADR '
        CI
        OUT
L27     CLL ST
        BT L27
        TST '.END'
        BE
        CL 'END'
        OUT
L26     R
        END"""

/**
 * Val Schorre's META II Virtual Machine.
 */
class MetaIIVM {
    private val instructions = mutableListOf<MetaInstruction>()
    private val labels = mutableMapOf<String, Int>()

    fun loadAssembly(assemblyText: String): MetaIIVM {
        instructions.clear()
        labels.clear()

        val labelRegex = Regex("""^(\S+)\s*(.*)$""")
        val opRegex = Regex("""^([A-Z0-9]+)(?:\s+(.*))?$""")

        for (rawLine in assemblyText.lines()) {
            if (rawLine.isBlank()) continue

            var label: String? = null
            var rest: String = rawLine

            if (!rawLine.first().isWhitespace()) {
                val match = labelRegex.matchEntire(rawLine)
                if (match != null) {
                    label = match.groupValues[1]
                    rest = match.groupValues[2]
                }
            } else {
                rest = rawLine.trim()
            }

            if (rest.isBlank()) {
                if (label != null) {
                    labels[label] = instructions.size
                }
                continue
            }

            val opMatch = opRegex.matchEntire(rest)
                ?: throw IllegalArgumentException("Invalid META II assembly line: \"$rawLine\"")

            val op = opMatch.groupValues[1]
            val arg = opMatch.groupValues[2].trim().takeIf { it.isNotEmpty() }

            if (label != null) {
                labels[label] = instructions.size
            }

            instructions.add(MetaInstruction(label = label, op = op, arg = arg))
        }

        return this
    }

    fun run(input: String, maxSteps: Int = 100_000): CompileResult {
        if (instructions.isEmpty()) {
            return CompileResult(success = false, output = "", error = "No instructions loaded.", steps = 0)
        }

        var pos = 0
        var sw = false
        var token = ""
        val outLine = StringBuilder()
        var labelPrefix = false
        var nextGenLabel = 1
        val outputLines = mutableListOf<String>()

        data class Frame(val returnPc: Int, var l1: String? = null, var l2: String? = null)
        val stack = mutableListOf(Frame(returnPc = -1))

        var pc = 0
        val adrIdx = instructions.indexOfFirst { it.op == "ADR" }
        if (adrIdx != -1) {
            val entryRule = instructions[adrIdx].arg
            if (entryRule != null) {
                val target = labels[entryRule]
                    ?: return CompileResult(
                        success = false,
                        output = "",
                        error = "Entry rule \"$entryRule\" not found.",
                        steps = 0,
                    )
                pc = target
            }
        }

        fun skipWs() {
            while (pos < input.length && input[pos].isWhitespace()) {
                pos++
            }
        }

        fun unquote(s: String): String {
            return if (s.length >= 2 && s.first() == '\'' && s.last() == '\'') {
                s.substring(1, s.length - 1)
            } else {
                s
            }
        }

        val idRegex = Regex("""^[A-Za-z_][A-Za-z0-9_]*""")
        val numRegex = Regex("""^-?\d+(?:\.\d+)?""")

        var steps = 0
        while (pc in instructions.indices) {
            steps++
            if (steps > maxSteps) {
                return CompileResult(
                    success = false,
                    output = outputLines.joinToString("\n"),
                    error = "VM step limit ($maxSteps) exceeded (possible left recursion).",
                    steps = steps,
                )
            }

            val ins = instructions[pc]
            val frame = stack.last()

            when (ins.op) {
                "TST" -> {
                    skipWs()
                    val lit = unquote(ins.arg ?: "")
                    if (input.startsWith(lit, pos)) {
                        token = lit
                        pos += lit.length
                        sw = true
                    } else {
                        sw = false
                    }
                    pc++
                }

                "ID" -> {
                    skipWs()
                    val m = idRegex.find(input.substring(pos))
                    if (m != null) {
                        token = m.value
                        pos += token.length
                        sw = true
                    } else {
                        sw = false
                    }
                    pc++
                }

                "NUM" -> {
                    skipWs()
                    val m = numRegex.find(input.substring(pos))
                    if (m != null) {
                        token = m.value
                        pos += token.length
                        sw = true
                    } else {
                        sw = false
                    }
                    pc++
                }

                "SR" -> {
                    skipWs()
                    if (pos < input.length && input[pos] == '\'') {
                        var end = pos + 1
                        while (end < input.length && input[end] != '\'') {
                            if (input[end] == '\\' && end + 1 < input.length) end++
                            end++
                        }
                        if (end < input.length && input[end] == '\'') {
                            token = input.substring(pos, end + 1)
                            pos = end + 1
                            sw = true
                        } else {
                            sw = false
                        }
                    } else {
                        sw = false
                    }
                    pc++
                }

                "CLL" -> {
                    val target = labels[ins.arg ?: ""]
                        ?: return CompileResult(
                            success = false,
                            output = outputLines.joinToString("\n"),
                            error = "Undefined rule \"${ins.arg}\"",
                            steps = steps,
                        )
                    stack.add(Frame(returnPc = pc + 1))
                    pc = target
                }

                "R" -> {
                    val popped = stack.removeAt(stack.lastIndex)
                    if (popped.returnPc == -1) {
                        return CompileResult(
                            success = true,
                            output = outputLines.joinToString("\n"),
                            error = null,
                            steps = steps,
                        )
                    }
                    pc = popped.returnPc
                }

                "SET" -> {
                    sw = true
                    pc++
                }

                "B" -> {
                    val target = labels[ins.arg ?: ""]
                        ?: return CompileResult(
                            success = false,
                            output = outputLines.joinToString("\n"),
                            error = "Undefined label \"${ins.arg}\"",
                            steps = steps,
                        )
                    pc = target
                }

                "BT" -> {
                    if (sw) {
                        val target = labels[ins.arg ?: ""]
                            ?: return CompileResult(
                                success = false,
                                output = outputLines.joinToString("\n"),
                                error = "Undefined label \"${ins.arg}\"",
                                steps = steps,
                            )
                        pc = target
                    } else {
                        pc++
                    }
                }

                "BF" -> {
                    if (!sw) {
                        val target = labels[ins.arg ?: ""]
                            ?: return CompileResult(
                                success = false,
                                output = outputLines.joinToString("\n"),
                                error = "Undefined label \"${ins.arg}\"",
                                steps = steps,
                            )
                        pc = target
                    } else {
                        pc++
                    }
                }

                "BE" -> {
                    if (!sw) {
                        val endSnippet = (pos + 24).coerceAtMost(input.length)
                        val snippet = input.substring(pos, endSnippet).replace('\n', ' ')
                        return CompileResult(
                            success = false,
                            output = outputLines.joinToString("\n"),
                            error = "Syntax error near offset $pos: \"$snippet\"",
                            steps = steps,
                        )
                    }
                    pc++
                }

                "CL" -> {
                    outLine.append(unquote(ins.arg ?: ""))
                    pc++
                }

                "CI" -> {
                    outLine.append(token)
                    pc++
                }

                "GN1" -> {
                    val gen = frame.l1 ?: "L${nextGenLabel++}".also { frame.l1 = it }
                    outLine.append(gen)
                    pc++
                }

                "GN2" -> {
                    val gen = frame.l2 ?: "L${nextGenLabel++}".also { frame.l2 = it }
                    outLine.append(gen)
                    pc++
                }

                "LB" -> {
                    labelPrefix = true
                    pc++
                }

                "OUT" -> {
                    val line = outLine.toString()
                    outputLines.add(if (labelPrefix) line else "  $line")
                    outLine.clear()
                    labelPrefix = false
                    pc++
                }

                "END" -> {
                    return CompileResult(
                        success = true,
                        output = outputLines.joinToString("\n"),
                        error = null,
                        steps = steps,
                    )
                }

                else -> {
                    return CompileResult(
                        success = false,
                        output = outputLines.joinToString("\n"),
                        error = "Unknown opcode \"${ins.op}\"",
                        steps = steps,
                    )
                }
            }
        }

        return CompileResult(
            success = sw,
            output = outputLines.joinToString("\n"),
            error = if (sw) null else "Unexpected end of VM instructions.",
            steps = steps,
        )
    }
}

object MetaIICompiler {
    fun compileGrammar(grammarSource: String): CompileResult {
        val vm = MetaIIVM().loadAssembly(BOOTSTRAP_META_II_ASM)
        return vm.run(grammarSource)
    }

    fun compileWithGrammar(grammarSource: String, programSource: String): TwoStageCompileResult {
        val stage1 = compileGrammar(grammarSource)
        if (!stage1.success) {
            return TwoStageCompileResult(
                success = false,
                output = stage1.output,
                assembly = stage1.output,
                error = stage1.error,
                steps = stage1.steps,
            )
        }
        val vm = MetaIIVM().loadAssembly(stage1.output)
        val stage2 = vm.run(programSource)
        return TwoStageCompileResult(
            success = stage2.success,
            output = stage2.output,
            assembly = stage1.output,
            error = stage2.error,
            steps = stage2.steps,
        )
    }
}
