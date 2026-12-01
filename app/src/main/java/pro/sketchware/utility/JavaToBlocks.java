package pro.sketchware.utility;

import com.besome.sketch.beans.BlockBean;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Best-effort converter from a snippet of Java statements to logic-editor blocks.
 * Known statements become real blocks; anything else becomes one
 * "add source directly" block per statement (never one big block).
 */
public class JavaToBlocks {
    private static final int C_VAR = 0xffee7d16, C_CTRL = 0xffe1a92a, C_ACT = 0xff5cb722, C_VIEW = 0xff2ca5e2;
    private static final Pattern ASSIGN = Pattern.compile("^([A-Za-z_]\\w*)\\s*=\\s*(.+)$", Pattern.DOTALL);
    private static final Pattern NUMBER = Pattern.compile("^-?\\d+(\\.\\d+)?$");
    private static final Pattern STRING = Pattern.compile("^\"((?:[^\"\\\\]|\\\\.)*)\"$");
    private static final Pattern TOAST = Pattern.compile("^(?:SketchwareUtil\\.)?showMessage\\(\\s*(?:getApplicationContext\\(\\)\\s*,)?\\s*(.+)\\)$", Pattern.DOTALL);
    private static final Pattern FOR = Pattern.compile("^for\\s*\\(\\s*int\\s+(\\w+)\\s*=\\s*0\\s*;\\s*\\1\\s*<\\s*([^;]+);\\s*\\1\\+\\+\\s*\\)\\s*$");

    private int nextId;
    public int converted, fallback;

    public JavaToBlocks(int startId) {
        nextId = startId;
    }

    public static ArrayList<BlockBean> convert(String code, int startId, int[] stats) {
        JavaToBlocks c = new JavaToBlocks(startId);
        ArrayList<BlockBean> out = new ArrayList<>();
        c.parseList(code, out);
        if (stats != null && stats.length >= 2) {
            stats[0] = c.converted;
            stats[1] = c.fallback;
        }
        return out;
    }

    /** Parses a statement list, appends beans to out, links them with nextBlock. Returns first id or -1. */
    private int parseList(String code, ArrayList<BlockBean> out) {
        BlockBean prev = null;
        int first = -1;
        for (String stmt : split(code)) {
            ArrayList<BlockBean> beans = new ArrayList<>();
            BlockBean head = parseStatement(stmt.trim(), beans);
            if (head == null) continue;
            if (prev != null) prev.nextBlock = Integer.parseInt(head.id);
            else first = Integer.parseInt(head.id);
            out.addAll(beans);
            prev = head;
        }
        return first;
    }

    private BlockBean make(String spec, String type, String op, int color) {
        BlockBean b = new BlockBean(String.valueOf(nextId++), spec, type, "", op);
        b.color = color;
        return b;
    }

    private BlockBean asd(String stmt, ArrayList<BlockBean> out) {
        BlockBean b = make("add source directly %s.inputOnly", " ", "addSourceDirectly", C_ACT);
        b.parameters.add(stmt);
        out.add(b);
        fallback++;
        return b;
    }

    private static String literal(String v) {
        v = v.trim();
        Matcher m = STRING.matcher(v);
        if (m.matches()) return m.group(1);
        return null;
    }

    private BlockBean parseStatement(String s, ArrayList<BlockBean> out) {
        if (s.isEmpty() || s.equals(";")) return null;
        if (s.endsWith(";")) s = s.substring(0, s.length() - 1).trim();

        if (s.startsWith("if") && s.matches("(?s)^if\\s*\\(.*")) {
            BlockBean b = parseIf(s, out);
            if (b != null) return b;
            return asd(s, out);
        }
        int brace = topLevelIndex(s, '{');
        if (brace > 0 && s.endsWith("}")) {
            Matcher f = FOR.matcher(s.substring(0, brace).trim());
            if (f.matches()) {
                BlockBean b = make("repeat %d", "c", "repeat", C_CTRL);
                b.parameters.add(f.group(2).trim());
                out.add(b);
                ArrayList<BlockBean> inner = new ArrayList<>();
                b.subStack1 = parseList(s.substring(brace + 1, s.length() - 1), inner);
                out.addAll(inner);
                converted++;
                return b;
            }
            return asd(s, out);
        }
        if (s.equals("finish()")) {
            BlockBean b = make("finish activity", "f", "finishActivity", C_ACT);
            out.add(b);
            converted++;
            return b;
        }
        Matcher t = TOAST.matcher(s);
        if (t.matches()) {
            String arg = t.group(1).trim();
            String lit = literal(arg);
            if (lit != null) {
                BlockBean b = make("toast %s", " ", "doToast", C_VIEW);
                b.parameters.add(lit);
                out.add(b);
                converted++;
                return b;
            }
        }
        if (s.matches("^[A-Za-z_]\\w*\\+\\+$") || s.matches("^[A-Za-z_]\\w*--$")) {
            boolean inc = s.endsWith("++");
            BlockBean b = make(inc ? "increase %m.varInt by 1" : "decrease %m.varInt by 1", " ", inc ? "increaseInt" : "decreaseInt", C_VAR);
            b.parameters.add(s.substring(0, s.length() - 2));
            out.add(b);
            converted++;
            return b;
        }
        Matcher a = ASSIGN.matcher(s);
        if (a.matches() && !s.contains("==") && !s.matches("^\\w+\\s*=\\s*new .*")) {
            String name = a.group(1), val = a.group(2).trim();
            BlockBean b = null;
            String lit = literal(val);
            if (val.equals("true") || val.equals("false")) {
                b = make("set %m.varBool to %b", " ", "setVarBoolean", C_VAR);
                b.parameters.add(name);
                b.parameters.add(val);
            } else if (NUMBER.matcher(val).matches()) {
                b = make("set %m.varInt to %d", " ", "setVarInt", C_VAR);
                b.parameters.add(name);
                b.parameters.add(val);
            } else if (lit != null) {
                b = make("set %m.varStr to %s", " ", "setVarString", C_VAR);
                b.parameters.add(name);
                b.parameters.add(lit);
            }
            if (b != null) {
                out.add(b);
                converted++;
                return b;
            }
        }
        return asd(s + ";", out);
    }

    private BlockBean parseIf(String s, ArrayList<BlockBean> out) {
        int open = s.indexOf('(');
        int close = matching(s, open, '(', ')');
        if (close < 0) return null;
        String cond = s.substring(open + 1, close).trim();
        String rest = s.substring(close + 1).trim();
        if (!rest.startsWith("{")) return null;
        int end = matching(rest, 0, '{', '}');
        if (end < 0) return null;
        String thenBody = rest.substring(1, end);
        String tail = rest.substring(end + 1).trim();
        String elseBody = null;
        if (tail.startsWith("else")) {
            String e = tail.substring(4).trim();
            if (e.startsWith("{") && matching(e, 0, '{', '}') == e.length() - 1) {
                elseBody = e.substring(1, e.length() - 1);
            } else if (e.startsWith("if")) {
                elseBody = e; // else-if chain: nested if inside the else stack
            } else return null;
        } else if (!tail.isEmpty()) return null;

        boolean hasElse = elseBody != null;
        BlockBean b = make("if %b then", hasElse ? "e" : "c", hasElse ? "ifElse" : "if", C_CTRL);
        b.parameters.add(cond);
        out.add(b);
        converted++;
        ArrayList<BlockBean> inner = new ArrayList<>();
        b.subStack1 = parseList(thenBody, inner);
        if (hasElse) b.subStack2 = parseList(elseBody, inner);
        out.addAll(inner);
        return b;
    }

    /** Splits code into top-level statements (by ';' and balanced {} blocks). */
    static List<String> split(String code) {
        List<String> res = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int depth = 0, par = 0;
        boolean inStr = false, inChar = false, lineC = false, blockC = false;
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            char n = i + 1 < code.length() ? code.charAt(i + 1) : 0;
            if (lineC) { if (c == '\n') lineC = false; continue; }
            if (blockC) { if (c == '*' && n == '/') { blockC = false; i++; } continue; }
            if (!inStr && !inChar && c == '/' && n == '/') { lineC = true; continue; }
            if (!inStr && !inChar && c == '/' && n == '*') { blockC = true; i++; continue; }
            cur.append(c);
            if (inStr) { if (c == '\\') { cur.append(n); i++; } else if (c == '"') inStr = false; continue; }
            if (inChar) { if (c == '\\') { cur.append(n); i++; } else if (c == '\'') inChar = false; continue; }
            if (c == '"') inStr = true;
            else if (c == '\'') inChar = true;
            else if (c == '(') par++;
            else if (c == ')') par--;
            else if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0 && par == 0) {
                    // keep "else" continuation attached
                    int j = i + 1;
                    while (j < code.length() && Character.isWhitespace(code.charAt(j))) j++;
                    if (!code.startsWith("else", j)) {
                        res.add(cur.toString());
                        cur.setLength(0);
                    }
                }
            } else if (c == ';' && depth == 0 && par == 0) {
                res.add(cur.toString());
                cur.setLength(0);
            }
        }
        if (cur.toString().trim().length() > 0) res.add(cur.toString());
        return res;
    }

    private static int topLevelIndex(String s, char target) {
        int par = 0;
        boolean inStr = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inStr) { if (c == '\\') i++; else if (c == '"') inStr = false; continue; }
            if (c == '"') inStr = true;
            else if (c == '(') par++;
            else if (c == ')') par--;
            else if (c == target && par == 0) return i;
        }
        return -1;
    }

    private static int matching(String s, int open, char o, char c) {
        int d = 0;
        boolean inStr = false;
        for (int i = open; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (inStr) { if (ch == '\\') i++; else if (ch == '"') inStr = false; continue; }
            if (ch == '"') inStr = true;
            else if (ch == o) d++;
            else if (ch == c && --d == 0) return i;
        }
        return -1;
    }
}
