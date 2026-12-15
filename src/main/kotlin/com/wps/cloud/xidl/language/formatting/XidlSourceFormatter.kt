package com.wps.cloud.xidl.language.formatting

/**
 * 与 VSCode 插件 (`vscode-xidl/stage/cmd/xidl-lsp/format.go`) 逐规则 1:1 对齐的 XIDL 源码格式化引擎。
 *
 * 采用与 `xidl-lsp` 完全一致的 token 流与括号/操作状态机实现：
 *  - 默认 2 空格缩进（遵循 GoLand Code Style 的 Tab/Space 与缩进宽度配置）；
 *  - 完整保留 `//` 与 `/* ... */` 注释（含行尾注释）；
 *  - 多参数注解 `@tags { "a", "b" }` / `@allof { ... }` / 自定义 `@foo { ... }` 折叠为单行；
 *  - 路径参数 `/{@xtype "int64" id: string}` 折叠为单行且 `{` / `}` 内侧紧贴；
 *  - HTTP operation 请求段（`?`/`!`/`~`/`.`）与响应段（`!!`/状态码）缩进 +1，`.` 紧贴（`.body`），`;` 与方法同列；
 *  - 自动拆分同行多属性/注解后换行、折叠多余空行（最多保留 1 个空行）、去除行尾空格并保留末尾单个 `\n`；
 *  - 遇到未闭合字符串或块注释等词法错误时原样返回，绝不破坏用户输入。
 */
object XidlSourceFormatter {

    data class FormatOptions(
        val indentUnit: String = "  ",
        val maxBlankLines: Int = 1,
        val keepTrailingWS: Boolean = false,
    ) {
        fun normalized(): FormatOptions = copy(
            indentUnit = if (indentUnit.isEmpty()) "  " else indentUnit,
            maxBlankLines = if (maxBlankLines <= 0) 1 else maxBlankLines,
        )
    }

    fun formatSource(src: String, options: FormatOptions = FormatOptions()): String {
        val opts = options.normalized()
        val (toks, hadErr) = tokenize(src)
        if (hadErr) return src
        if (toks.isEmpty()) {
            return if (src.trim().isEmpty()) "" else src
        }
        val state = FormatterState(opts, toks)
        state.run()
        var out = state.output()
        if (!opts.keepTrailingWS) {
            out = trimTrailingWS(out)
        }
        out = out.trimEnd('\n') + "\n"
        return out
    }

    // -------------------------------------------------------------------------
    // Token stream（与 Go text/scanner 行为完全一致）
    // -------------------------------------------------------------------------

    private enum class TokKind {
        IDENT,
        ANNOTATION,
        NUMBER,
        STRING,
        RAW_STRING,
        LINE_COMMENT,
        BLOCK_COMMENT,
        PUNCT,
    }

    private data class Tok(
        val kind: TokKind,
        val text: String,
        val line: Int,
        val col: Int,
        val leadingLines: Int,
    )

    private fun tokenize(src: String): Pair<List<Tok>, Boolean> {
        val len = src.length
        var pos = 0
        var line = 1
        var lineStart = 0
        var prevEndLine = 1
        var hadErr = false
        val out = ArrayList<Tok>()

        fun advanceOne(): Int {
            val cp = src.codePointAt(pos)
            pos += Character.charCount(cp)
            if (cp == '\n'.code) {
                line++
                lineStart = pos
            }
            return cp
        }

        fun peek(): Int = if (pos < len) src.codePointAt(pos) else -1
        fun peekNextChar(): Int {
            if (pos >= len) return -1
            val nextPos = pos + Character.charCount(src.codePointAt(pos))
            return if (nextPos < len) src.codePointAt(nextPos) else -1
        }

        while (pos < len) {
            // 跳过空白（' ', '\t', '\r', '\n'）
            var cp = peek()
            while (cp == ' '.code || cp == '\t'.code || cp == '\r'.code || cp == '\n'.code) {
                advanceOne()
                cp = peek()
            }
            if (cp < 0) break

            val startPos = pos
            val startLine = line
            val startCol = pos - lineStart + 1
            val leading = maxOf(0, startLine - prevEndLine)

            val kind: TokKind = when {
                // 标识符或 @注解
                isIdentStart(cp) -> {
                    advanceOne()
                    while (pos < len && isIdentPart(peek())) {
                        advanceOne()
                    }
                    if (cp == '@'.code) TokKind.ANNOTATION else TokKind.IDENT
                }
                // 行注释 // ...
                cp == '/'.code && peekNextChar() == '/'.code -> {
                    advanceOne()
                    advanceOne()
                    while (pos < len && peek() != '\n'.code) {
                        advanceOne()
                    }
                    TokKind.LINE_COMMENT
                }
                // 块注释 /* ... */
                cp == '/'.code && peekNextChar() == '*'.code -> {
                    advanceOne()
                    advanceOne()
                    var closed = false
                    while (pos < len) {
                        val c = advanceOne()
                        if (c == '*'.code && peek() == '/'.code) {
                            advanceOne()
                            closed = true
                            break
                        }
                    }
                    if (!closed) hadErr = true
                    TokKind.BLOCK_COMMENT
                }
                // 双引号字符串 "..."
                cp == '"'.code -> {
                    advanceOne()
                    var closed = false
                    while (pos < len) {
                        val c = advanceOne()
                        if (c == '\n'.code) {
                            hadErr = true
                            break
                        }
                        if (c == '"'.code) {
                            closed = true
                            break
                        }
                        if (c == '\\'.code) {
                            if (pos >= len) {
                                hadErr = true
                                break
                            }
                            val esc = advanceOne()
                            if (esc == '\n'.code) {
                                hadErr = true
                                break
                            }
                            if (!consumeValidEscapeTail(esc, ::peek, ::advanceOne)) {
                                hadErr = true
                            }
                        }
                    }
                    if (!closed) hadErr = true
                    TokKind.STRING
                }
                // 反引号原始字符串 `...`
                cp == '`'.code -> {
                    advanceOne()
                    var closed = false
                    while (pos < len) {
                        val c = advanceOne()
                        if (c == '`'.code) {
                            closed = true
                            break
                        }
                    }
                    if (!closed) hadErr = true
                    TokKind.RAW_STRING
                }
                // 数字（整数 / 浮点数，含 `.5`）
                isAsciiDigit(cp) || (cp == '.'.code && isAsciiDigit(peekNextChar())) -> {
                    if (!scanNumber(::peek, ::advanceOne)) {
                        hadErr = true
                    }
                    TokKind.NUMBER
                }
                // 单字符标点
                else -> {
                    advanceOne()
                    TokKind.PUNCT
                }
            }

            val text = src.substring(startPos, pos)
            out.add(Tok(kind, text, startLine, startCol, leading))
            prevEndLine = startLine + text.count { it == '\n' }
        }

        return out to hadErr
    }

    private fun isIdentStart(cp: Int): Boolean =
        cp == '_'.code || cp == '@'.code || Character.isLetter(cp)

    private fun isIdentPart(cp: Int): Boolean =
        cp == '_'.code || Character.isLetter(cp) || Character.isDigit(cp)

    private fun isAsciiDigit(cp: Int): Boolean = cp in '0'.code..'9'.code
    private fun isHexDigit(cp: Int): Boolean =
        cp in '0'.code..'9'.code || cp in 'a'.code..'f'.code || cp in 'A'.code..'F'.code

    private fun consumeValidEscapeTail(
        esc: Int,
        peek: () -> Int,
        advanceOne: () -> Int,
    ): Boolean {
        return when (esc) {
            'a'.code, 'b'.code, 'f'.code, 'n'.code, 'r'.code, 't'.code, 'v'.code, '\\'.code, '"'.code -> true
            in '0'.code..'7'.code -> {
                repeat(2) {
                    val c = peek()
                    if (c !in '0'.code..'7'.code) return false
                    advanceOne()
                }
                true
            }
            'x'.code -> consumeHexDigits(2, peek, advanceOne)
            'u'.code -> consumeHexDigits(4, peek, advanceOne)
            'U'.code -> consumeHexDigits(8, peek, advanceOne)
            else -> false
        }
    }

    private fun consumeHexDigits(count: Int, peek: () -> Int, advanceOne: () -> Int): Boolean {
        repeat(count) {
            if (!isHexDigit(peek())) return false
            advanceOne()
        }
        return true
    }

    private fun scanNumber(peek: () -> Int, advanceOne: () -> Int): Boolean {
        var ch = peek()
        if (ch == '0'.code) {
            advanceOne()
            val next = peek()
            when (next) {
                'x'.code, 'X'.code -> {
                    advanceOne()
                    var digits = 0
                    while (isHexDigit(peek()) || peek() == '_'.code) {
                        if (isHexDigit(peek())) digits++
                        advanceOne()
                    }
                    return digits > 0
                }
                'b'.code, 'B'.code -> {
                    advanceOne()
                    var digits = 0
                    while (peek() == '0'.code || peek() == '1'.code || peek() == '_'.code) {
                        if (peek() == '0'.code || peek() == '1'.code) digits++
                        advanceOne()
                    }
                    return digits > 0
                }
                'o'.code, 'O'.code -> {
                    advanceOne()
                    var digits = 0
                    while (peek() in '0'.code..'7'.code || peek() == '_'.code) {
                        if (peek() in '0'.code..'7'.code) digits++
                        advanceOne()
                    }
                    return digits > 0
                }
            }
        }

        while (isAsciiDigit(peek()) || peek() == '_'.code) {
            advanceOne()
        }
        if (peek() == '.'.code) {
            advanceOne()
            while (isAsciiDigit(peek()) || peek() == '_'.code) {
                advanceOne()
            }
        }
        ch = peek()
        if (ch == 'e'.code || ch == 'E'.code) {
            advanceOne()
            val sign = peek()
            if (sign == '+'.code || sign == '-'.code) {
                advanceOne()
            }
            var expDigits = 0
            while (isAsciiDigit(peek()) || peek() == '_'.code) {
                if (isAsciiDigit(peek())) expDigits++
                advanceOne()
            }
            if (expDigits == 0) return false
        }
        return true
    }

    // -------------------------------------------------------------------------
    // Formatter state machine（与 format.go 逐行等价）
    // -------------------------------------------------------------------------

    private enum class FrameKind {
        TOP,
        BLOCK,
        ANNO_BLOCK,
        PATH_PARAM,
        PAREN,
        BRACKET,
        ANGLE,
    }

    private data class BracketFrame(
        val kind: FrameKind,
        var inOperation: Boolean = false,
    )

    private enum class AnnKind { ZERO, ONE, MULTI }

    private class FormatterState(
        private val opts: FormatOptions,
        private val toks: List<Tok>,
    ) {
        private var i = 0
        private val buf = StringBuilder()
        private val stack = mutableListOf(BracketFrame(FrameKind.TOP))
        private var prev: Tok? = null
        private var atLineStart = true
        private var annotationJustEnded = false
        private var annOneArgsLeft = 0
        private var inAnnotationBlock = false

        fun run() {
            atLineStart = true
            while (i < toks.size) {
                emit(toks[i])
                i++
            }
        }

        fun output(): String = buf.toString()

        private fun emit(t: Tok) {
            val top = stack.last()
            val p = prev
            var leading = t.leadingLines
            if ((top.kind == FrameKind.ANNO_BLOCK || top.kind == FrameKind.PATH_PARAM) &&
                p?.kind != TokKind.LINE_COMMENT
            ) {
                leading = 0
            }

            // 1) 决定是否换行及空行数
            val (wantBreak, baseBlanks) = needLineBreakBefore(t)
            if (p != null && (wantBreak || leading >= 1)) {
                var blanks = baseBlanks
                val extra = leading - 1
                if (extra > blanks) blanks = extra
                if (blanks > opts.maxBlankLines) blanks = opts.maxBlankLines
                newline(blanks)
            }

            // 2) 决定同行空格
            if (!atLineStart && p != null && needSpaceBefore(t)) {
                buf.append(' ')
            }

            // 3) 行首缩进
            if (atLineStart) {
                writeIndent()
            }

            // 4) 输出 token 文本
            buf.append(t.text)
            atLineStart = false

            // 5) 更新栈与状态机
            onEmitted(t)
        }

        private fun needLineBreakBefore(t: Tok): Pair<Boolean, Int> {
            val p = prev ?: return false to 0
            val top = stack.last()

            if (p.kind == TokKind.LINE_COMMENT) {
                return true to 0
            }
            if (top.kind == FrameKind.ANNO_BLOCK || top.kind == FrameKind.PATH_PARAM) {
                return false to 0
            }
            if (t.kind == TokKind.LINE_COMMENT && t.leadingLines == 0) {
                return false to 0
            }
            if (t.kind == TokKind.BLOCK_COMMENT && t.leadingLines == 0) {
                return false to 0
            }

            if (p.kind == TokKind.PUNCT && p.text == "{" && top.kind == FrameKind.BLOCK) {
                return true to 0
            }
            if (t.kind == TokKind.PUNCT && t.text == "}" && top.kind == FrameKind.BLOCK) {
                return true to 0
            }
            if (p.kind == TokKind.PUNCT && p.text == ";") {
                return true to 0
            }
            if (p.kind == TokKind.PUNCT && p.text == "," && top.kind == FrameKind.BLOCK) {
                return true to 0
            }

            if (top.inOperation) {
                when {
                    t.kind == TokKind.PUNCT && t.text == "!" -> {
                        if (p.kind == TokKind.PUNCT && p.text == "!") {
                            return false to 0
                        }
                        return true to 0
                    }
                    t.kind == TokKind.PUNCT && (t.text == "?" || t.text == "~" || t.text == "." || t.text == ";") -> {
                        return true to 0
                    }
                    t.kind == TokKind.NUMBER && (p.kind != TokKind.PUNCT || (p.text != "," && p.text != "=")) -> {
                        return true to 0
                    }
                }
            }

            if (annotationJustEnded && (top.kind == FrameKind.BLOCK || top.kind == FrameKind.TOP)) {
                if (!(t.kind == TokKind.PUNCT && t.text == "}")) {
                    return true to 0
                }
            }

            if ((top.kind == FrameKind.BLOCK || top.kind == FrameKind.TOP) &&
                !firstChildOfBlock() &&
                !inRHSPosition() &&
                !inObjectHeader() &&
                startsNewPropertyAt(i)
            ) {
                return true to 0
            }

            return false to 0
        }

        private fun firstChildOfBlock(): Boolean {
            val p = prev ?: return false
            return p.kind == TokKind.PUNCT && p.text == "{"
        }

        private fun inRHSPosition(): Boolean {
            val p = prev ?: return false
            if (p.kind != TokKind.PUNCT) return false
            return p.text == ":" || p.text == "="
        }

        private fun inObjectHeader(): Boolean {
            val p = prev ?: return false
            if (p.kind != TokKind.IDENT) return false
            if (isHTTPMethod(p)) return true
            return p.text in OBJECT_KEYWORDS
        }

        private fun startsNewPropertyAt(idx: Int): Boolean {
            if (idx < 0 || idx >= toks.size) return false
            val t = toks[idx]
            return when (t.kind) {
                TokKind.ANNOTATION -> true
                TokKind.IDENT -> {
                    if (t.text in OBJECT_KEYWORDS) return true
                    if (isHTTPMethod(t)) return true
                    peekIsPropertyTail(idx + 1)
                }
                TokKind.STRING, TokKind.RAW_STRING -> peekIsPropertyTail(idx + 1)
                else -> false
            }
        }

        private fun peekIsPropertyTail(startIdx: Int): Boolean {
            var j = startIdx
            while (j < toks.size) {
                val t = toks[j]
                if (t.kind == TokKind.LINE_COMMENT || t.kind == TokKind.BLOCK_COMMENT) {
                    j++
                    continue
                }
                if (t.kind == TokKind.PUNCT && t.text == "?") {
                    j++
                    continue
                }
                return t.kind == TokKind.PUNCT && (t.text == ":" || t.text == "=")
            }
            return false
        }

        private fun needSpaceBefore(t: Tok): Boolean {
            val p = prev ?: return false
            val top = stack.last()

            // 路径参数 `/{@xtype "int64" id: string}`：花括号内侧紧贴
            if (top.kind == FrameKind.PATH_PARAM) {
                if (p.kind == TokKind.PUNCT && p.text == "{") return false
                if (t.kind == TokKind.PUNCT && t.text == "}") return false
            }
            // `/{` 紧贴
            if (t.kind == TokKind.PUNCT && t.text == "{" && p.kind == TokKind.PUNCT && p.text == "/" && top.inOperation) {
                return false
            }

            // `!!` 紧贴
            if (p.kind == TokKind.PUNCT && p.text == "!" && t.kind == TokKind.PUNCT && t.text == "!") {
                return false
            }

            // HTTP method + `/` 留 1 空格：`get /a/b`
            if (t.kind == TokKind.PUNCT && t.text == "/" && isHTTPMethod(p)) {
                return true
            }

            // Prev-token-side unconditional "no space after"
            if (p.kind == TokKind.PUNCT) {
                when (p.text) {
                    "(", "[", "<", "/", "*" -> return false
                    "." -> if (!top.inOperation) return false
                }
            }

            // Current-token-side strict "no space before"
            if (t.kind == TokKind.PUNCT) {
                when (t.text) {
                    ")", ">", ",", ";", ":", "?", ".", "/", "]" -> return false
                    "<" -> {
                        return !(p.kind == TokKind.IDENT && p.text == "map")
                    }
                    "[" -> {
                        if (p.kind == TokKind.PUNCT && p.text == "]") return false
                        if (p.kind == TokKind.IDENT && p.text != "chan") {
                            val next = peekNext()
                            val isSliceMarker = next != null && next.kind == TokKind.PUNCT && next.text == "]"
                            if (!isSliceMarker) {
                                if (top.kind == FrameKind.PAREN) {
                                    return p.text !in CONSTRAINT_BASE_TYPES
                                }
                                return false
                            }
                        }
                        return true
                    }
                }
            }

            // Remaining prev-token-side rules
            if (p.kind == TokKind.PUNCT) {
                when (p.text) {
                    "?" -> return t.kind == TokKind.PUNCT && t.text == "{"
                    "]" -> {
                        if (t.kind == TokKind.IDENT) return false
                        if (t.kind == TokKind.PUNCT && (t.text == "*" || t.text == "(")) return false
                        return true
                    }
                }
            }

            // Current-token-side "always space" tokens
            if (t.kind == TokKind.PUNCT) {
                when (t.text) {
                    "}", "{" -> return true
                    "(" -> return p.kind != TokKind.IDENT
                    "*", "-", "=" -> return true
                }
            }

            return true
        }

        private fun onEmitted(t: Tok) {
            updateAnnotationState(t)

            when (t.kind) {
                TokKind.PUNCT -> when (t.text) {
                    "{" -> {
                        val kind = when {
                            isAnnotationBrace() -> {
                                inAnnotationBlock = true
                                FrameKind.ANNO_BLOCK
                            }
                            isPathParamBrace() -> FrameKind.PATH_PARAM
                            else -> FrameKind.BLOCK
                        }
                        stack.add(BracketFrame(kind))
                    }
                    "}" -> {
                        if (stack.size > 1) {
                            val closed = stack.removeAt(stack.size - 1)
                            if (closed.kind == FrameKind.ANNO_BLOCK) {
                                inAnnotationBlock = false
                                annotationJustEnded = true
                            }
                        }
                    }
                    "(" -> stack.add(BracketFrame(FrameKind.PAREN))
                    ")" -> if (stack.size > 1) stack.removeAt(stack.size - 1)
                    "[" -> stack.add(BracketFrame(FrameKind.BRACKET))
                    "]" -> if (stack.size > 1) stack.removeAt(stack.size - 1)
                    "<" -> {
                        if (isAngleContext(prev)) {
                            stack.add(BracketFrame(FrameKind.ANGLE))
                        }
                    }
                    ">" -> {
                        if (stack.size > 1 && stack.last().kind == FrameKind.ANGLE) {
                            stack.removeAt(stack.size - 1)
                        }
                    }
                    ";" -> {
                        stack.last().inOperation = false
                    }
                }
                TokKind.IDENT -> {
                    if (isHTTPMethod(t)) {
                        val top = stack.last()
                        if (top.kind == FrameKind.BLOCK || top.kind == FrameKind.TOP) {
                            val next = peekNextNonComment()
                            if (next != null && next.kind == TokKind.PUNCT && next.text == "/") {
                                top.inOperation = true
                            }
                        }
                    }
                }
                else -> Unit
            }

            prev = t
        }

        private fun updateAnnotationState(t: Tok) {
            if (t.kind == TokKind.ANNOTATION) {
                when (classifyAnnotation(t.text)) {
                    AnnKind.ZERO -> annotationJustEnded = true
                    AnnKind.ONE -> {
                        annOneArgsLeft = 1
                        annotationJustEnded = false
                    }
                    AnnKind.MULTI -> {
                        annOneArgsLeft = 0
                        annotationJustEnded = false
                    }
                }
                return
            }

            if (annOneArgsLeft > 0 && t.kind != TokKind.LINE_COMMENT && t.kind != TokKind.BLOCK_COMMENT) {
                annOneArgsLeft--
                if (annOneArgsLeft == 0) {
                    annotationJustEnded = true
                }
                return
            }

            if (annotationJustEnded &&
                t.kind != TokKind.LINE_COMMENT &&
                t.kind != TokKind.BLOCK_COMMENT &&
                t.kind != TokKind.ANNOTATION
            ) {
                annotationJustEnded = false
            }
        }

        private fun isPathParamBrace(): Boolean {
            if (stack.isEmpty()) return false
            val top = stack.last()
            if (!top.inOperation) return false
            val p = prev ?: return false
            return p.kind == TokKind.PUNCT && p.text == "/"
        }

        private fun isAnnotationBrace(): Boolean {
            for (idx in i - 1 downTo 0) {
                val t = toks[idx]
                if (t.kind == TokKind.LINE_COMMENT || t.kind == TokKind.BLOCK_COMMENT) continue
                if (t.kind == TokKind.PUNCT && t.text == "{") continue
                return t.kind == TokKind.ANNOTATION
            }
            return false
        }

        private fun writeIndent() {
            val cur = toks.getOrNull(i)
            var depth = 0
            var operationAncestor = false
            for (fr in stack) {
                if (fr.kind == FrameKind.BLOCK) depth++
                if (fr.inOperation) operationAncestor = true
            }
            if (cur != null && cur.kind == TokKind.PUNCT && cur.text == "}" && depth > 0) {
                if (stack.last().kind == FrameKind.BLOCK) {
                    depth--
                }
            }
            if (operationAncestor && (cur == null || !tokenIsOperationHead(cur))) {
                depth++
            }
            repeat(depth) {
                buf.append(opts.indentUnit)
            }
        }

        private fun peekNext(): Tok? = toks.getOrNull(i + 1)

        private fun peekNextNonComment(): Tok? {
            for (j in i + 1 until toks.size) {
                val t = toks[j]
                if (t.kind == TokKind.LINE_COMMENT || t.kind == TokKind.BLOCK_COMMENT) continue
                return t
            }
            return null
        }

        private fun newline(blankLines: Int) {
            buf.append('\n')
            repeat(blankLines) { buf.append('\n') }
            atLineStart = true
        }
    }

    private fun isHTTPMethod(t: Tok): Boolean = t.kind == TokKind.IDENT && t.text in HTTP_METHODS

    private fun isAngleContext(prev: Tok?): Boolean =
        prev != null && prev.kind == TokKind.IDENT && prev.text == "map"

    private fun tokenIsOperationHead(t: Tok): Boolean {
        if (isHTTPMethod(t)) return true
        return t.kind == TokKind.PUNCT && t.text == ";"
    }

    private fun classifyAnnotation(name: String): AnnKind = when {
        name in ZERO_ARG_ANNOTATIONS -> AnnKind.ZERO
        name in ONE_ARG_ANNOTATIONS -> AnnKind.ONE
        name in MULTI_PARAM_ANNOTATIONS -> AnnKind.MULTI
        else -> AnnKind.MULTI
    }

    private fun trimTrailingWS(s: String): String =
        s.split('\n').joinToString("\n") { it.trimEnd(' ', '\t') }

    private val HTTP_METHODS = setOf("get", "post", "put", "patch", "delete", "options", "head")

    private val OBJECT_KEYWORDS = setOf(
        "app", "def", "cmd", "tag", "url", "version", "include", "module",
        "server", "schema", "endpoints", "middleware", "mcode", "mname",
        "mbasepath", "mdepends", "func", "xapi", "interceptors",
    )

    private val CONSTRAINT_BASE_TYPES = setOf(
        "int", "int8", "int16", "int32", "int64",
        "uint", "uint8", "uint16", "uint32", "uint64",
        "float32", "float64", "string", "RawMessage",
    )

    private val ZERO_ARG_ANNOTATIONS = setOf(
        "@noescape", "@omitempty", "@deprecated",
        "@pflag", "@pflagenv", "@order",
        "@nowrap", "@nodoc", "@norouter",
        "@nonstandard", "@external", "@i18n",
        "@approval_supported",
    )

    private val ONE_ARG_ANNOTATIONS = setOf(
        "@use", "@short", "@shorthand", "@long",
        "@min", "@name", "@desc", "@title",
        "@summary", "@table", "@column",
        "@template", "@format", "@server",
        "@parent", "@type", "@xtype", "@etype",
        "@level", "@timeout",
        "@register_gateway_with_auth",
        "@register_admin_with_auth",
    )

    private val MULTI_PARAM_ANNOTATIONS = setOf(
        "@prefix_server", "@tags", "@allof", "@oneof", "@anyof",
        "@middlewares", "@middleware_replace_map", "@x",
        "@permissions", "@aliases", "@scopes", "@identities",
        "@accountTags", "@companyTypes",
    )
}
