//! View-only, bounded Markdown projection. Never rewrite stored or outgoing messages.
use comrak::{
    nodes::{AstNode, ListType, NodeValue as V},
    parse_document, Arena, Options,
};
use regex::{Captures, Regex};
use serde::Serialize;
use std::sync::LazyLock;

const MAX_SOURCE: usize = 16 * 1024;

#[derive(Default, Serialize)]
struct Block {
    kind: &'static str,
    meta: String,
    runs: Vec<Run>,
    children: Vec<Block>,
}
impl Block {
    fn new(kind: &'static str, meta: impl Into<String>) -> Self {
        Self {
            kind,
            meta: meta.into(),
            ..Default::default()
        }
    }
}

#[derive(Default, Clone, Serialize)]
struct Run {
    text: String,
    #[serde(skip)]
    target: Option<String>,
    styles: Vec<&'static str>,
    url: String,
    spoiler: usize,
    #[serde(skip_serializing_if = "Option::is_none")]
    width: Option<u16>,
    #[serde(skip_serializing_if = "Option::is_none")]
    height: Option<u16>,
    #[serde(skip_serializing_if = "Option::is_none", rename = "widthPercent")]
    width_percent: Option<u16>,
}
impl Run {
    fn styled(text: &str, style: &'static str) -> Self {
        Self {
            text: text.into(),
            styles: if style.is_empty() {
                vec![]
            } else {
                vec![style]
            },
            ..Default::default()
        }
    }
}

// TS6 image sizes use whitespace in the destination, outside CommonMark's grammar.
// Convert legacy tags only in prose. Avoid touching any code or escaped markup.
fn compatibility(source: &str, options: &Options) -> String {
    static SIZE: LazyLock<Regex> = LazyLock::new(|| {
        Regex::new(r"(!\[[^\]\n]*\]\(https://[^\s]+?)\s+(?:\|\s*((?:width|height)=\d+%?(?:\s+(?:width|height)=\d+%?)?)|=(\d*%?)x(\d*))\)").unwrap()
    });
    static TAGS: LazyLock<Vec<(Regex, &str)>> = LazyLock::new(|| {
        [
            ("b", "**$1**"),
            ("i", "*$1*"),
            ("u", "++$1++"),
            ("s", "~~$1~~"),
            ("strike", "~~$1~~"),
            ("url", "[$1]($1)"),
            ("img", "![]($1)"),
            ("quote", "> $1"),
            ("center", ":::center\n$1\n:::"),
            ("left", ":::left\n$1\n:::"),
            ("right", ":::right\n$1\n:::"),
        ]
        .into_iter()
        .map(|(name, replacement)| {
            (
                Regex::new(&format!(r"(?i)\[{name}\](.+?)\[/{name}\]")).unwrap(),
                replacement,
            )
        })
        .chain([(
            Regex::new(r"(?i)\[url=(https?://[^\]\s]+)\](.+?)\[/url\]").unwrap(),
            "[$2]($1)",
        )])
        .collect()
    });
    static ITEM: LazyLock<Regex> =
        LazyLock::new(|| Regex::new(r"^ {0,3}(?:>|(?:[-+*]|[0-9]{1,9}[.)])\s)").unwrap());
    static LITERAL: LazyLock<Regex> = LazyLock::new(|| {
        Regex::new(r"(?i)\[code\]([^`\n]+?)\[/code\]|`+[^`\n]*`+|\\.|<@([1-9][0-9]{0,4}|[A-Za-z0-9+/]{27}=|_)\|([^<>\r\n]{1,256})>").unwrap()
    });
    // Consult the parser for block boundaries, including fences in lists and quotes.
    if !source.contains("<@")
        && !source.contains("[/")
        && !source.contains("![")
        && !source.lines().any(|line| ITEM.is_match(line))
    {
        return source.to_owned();
    }
    let mut protected = vec![false; source.lines().count() + 1];
    if source.contains('\n') && source.contains(['`', '~', '$', '[', '>', '-', '+', '*', '.', '<'])
    {
        let arena = Arena::new();
        for node in parse_document(&arena, source, options).descendants() {
            let data = node.data.borrow();
            if matches!(
                data.value,
                V::CodeBlock(_) | V::HtmlBlock(_) | V::MathBlock(_)
            ) {
                let range = data.sourcepos.start.line..=data.sourcepos.end.line;
                if let Some(lines) = protected.get_mut(range) {
                    lines.fill(true)
                }
            }
        }
    }
    let prose = |line: &str| {
        let mut s = SIZE.replace_all(line, |c: &Captures| {
            let dims = c
                .get(2)
                .map(|s| s.as_str().to_string())
                .unwrap_or_else(|| format!("width={} height={}", &c[3], &c[4]));
            format!("{} \"{}\")", &c[1], dims)
        });
        if s.contains("[/") {
            for (pattern, replacement) in TAGS.iter() {
                if pattern.is_match(&s) {
                    s = pattern.replace_all(&s, *replacement).into_owned().into();
                }
            }
        }
        s.into_owned()
    };
    let mut result = String::new();
    let mut after_item = false;
    let mut legacy_code = false;
    for (i, line) in source.split_inclusive('\n').enumerate() {
        if legacy_code {
            if line.trim().eq_ignore_ascii_case("[/code]") {
                result.push_str("```\n");
                legacy_code = false;
            } else {
                result.push_str(line)
            }
            continue;
        }
        if protected[i + 1] {
            result.push_str(line);
            after_item = false;
            continue;
        }
        if line.trim().eq_ignore_ascii_case("[code]")
            && !source.contains("```")
            && source
                .lines()
                .skip(i + 1)
                .any(|tail| tail.trim().eq_ignore_ascii_case("[/code]"))
        {
            legacy_code = true;
            result.push_str("```\n");
            after_item = false;
            continue;
        }
        let item = ITEM.is_match(line);
        if after_item && !item && !line.starts_with(char::is_whitespace) {
            result.push('\n');
        }
        after_item = item;
        if (!line.contains('[') && !line.contains("<@"))
            || line.starts_with("    ")
            || line.starts_with('\t')
        {
            result.push_str(line);
            continue;
        }
        let mut offset = 0;
        for literal in LITERAL.captures_iter(line) {
            let span = literal.get(0).unwrap();
            result.push_str(&prose(&line[offset..span.start()]));
            if let Some(code) = literal.get(1) {
                result.push('`');
                result.push_str(code.as_str());
                result.push('`');
            } else if let (Some(id), Some(name)) = (literal.get(2), literal.get(3)) {
                let id = id.as_str();
                if (id == "_" && name.as_str() != "everyone")
                    || (id.len() <= 5 && id != "_" && id.parse::<u16>().is_err())
                {
                    result.push_str(span.as_str());
                } else {
                    // Protect punctuation in nicknames from Markdown and BBCode.
                    result.push('\u{e000}');
                    result.push_str(id);
                    result.push(':');
                    for ch in name.as_str().chars() {
                        if ch.is_ascii_punctuation() {
                            result.push_str(&format!("&#{};", ch as u32));
                        } else {
                            result.push(ch);
                        }
                    }
                    result.push('\u{e001}');
                }
            } else {
                result.push_str(span.as_str())
            }
            offset = span.end();
        }
        result.push_str(&prose(&line[offset..]));
    }
    result
}

fn destination(url: &str) -> String {
    let Ok(parsed) = reqwest::Url::parse(url) else {
        return String::new();
    };
    match parsed.scheme() {
        "http" | "https"
            if parsed.host().is_some()
                && parsed.username().is_empty()
                && parsed.password().is_none() =>
        {
            parsed.into()
        }
        "mailto" if !url.contains(['\r', '\n', '?']) => parsed.into(),
        _ => String::new(),
    }
}

fn highlight(code: &str, lang: &str) -> Vec<Run> {
    static TOKENS: LazyLock<Regex> = LazyLock::new(|| {
        Regex::new(r#"(?m)//[^\n]*|/\*(?s:.*?)\*/|\#[^\n]*|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|\b[0-9]+(?:\.[0-9]+)?\b|[a-zA-Z_][a-zA-Z_0-9]*"#).unwrap()
    });
    if lang.is_empty()
        || matches!(
            lang.to_ascii_lowercase().as_str(),
            "mermaid" | "txt" | "text" | "plaintext"
        )
    {
        return vec![Run::styled(code, "")];
    }
    let mut out = Vec::new();
    let mut offset = 0;
    for token in TOKENS.find_iter(code) {
        let s = token.as_str();
        let style = match s {
            "import" | "from" | "as" | "def" | "return" | "for" | "in" | "if" | "elif" | "else"
            | "while" | "break" | "continue" | "not" | "and" | "or" | "try" | "except"
            | "catch" | "throw" | "new" | "class" | "function" | "const" | "var" | "let" | "fn"
            | "func" | "fun" | "val" | "public" | "private" | "static" | "void" | "struct"
            | "enum" | "impl" | "use" | "mut" | "match" | "async" | "await" | "true" | "false"
            | "null" | "True" | "False" | "None" | "SELECT" | "WHERE" | "FROM" => "keyword",
            _ if s.starts_with(['#', '/']) => "comment",
            _ if s.starts_with(['"', '\'']) => "string",
            _ if s.as_bytes()[0].is_ascii_digit() => "number",
            _ if code[token.end()..].starts_with('(') => "function",
            _ => continue,
        };
        if offset < token.start() {
            out.push(Run::styled(&code[offset..token.start()], ""))
        }
        if out.len() >= 2048 {
            return vec![Run::styled(code, "")];
        }
        out.push(Run::styled(s, style));
        offset = token.end();
    }
    if offset < code.len() {
        out.push(Run::styled(&code[offset..], ""))
    }
    out
}

fn inline<'a>(node: &'a AstNode<'a>, mut run: Run, block: &mut Block, spoilers: &mut usize) {
    match &node.data.borrow().value {
        V::Text(t) if t.contains('\u{e000}') => {
            static TOKEN: LazyLock<Regex> = LazyLock::new(|| {
                Regex::new(r"\x{e000}([^:\x{e000}]+):([^\x{e001}]+)\x{e001}").unwrap()
            });
            let mut offset = 0;
            for c in TOKEN.captures_iter(t) {
                let span = c.get(0).unwrap();
                if offset < span.start() {
                    block.runs.push(Run {
                        text: t[offset..span.start()].into(),
                        ..run.clone()
                    });
                }
                let mut mark = run.clone();
                mark.target = Some(c[1].to_string());
                mark.styles.extend(["mention", "bold"]);
                let name = if c[1].len() == 28 {
                    percent_encoding::percent_decode_str(&c[2])
                        .decode_utf8_lossy()
                        .into_owned()
                } else {
                    c[2].replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .replace("&amp;", "&")
                };
                mark.text = format!("@{}", name.replace(char::is_control, " "));
                block.runs.push(mark);
                offset = span.end();
            }
            run.text = t[offset..].to_string();
        }
        V::Text(t) => run.text = t.to_string(),
        V::HtmlInline(t) => run.text = t.clone(),
        V::ShortCode(t) => run.text = t.emoji.clone(),
        V::SoftBreak | V::LineBreak => run.text = "\n".into(),
        V::Math(m) => {
            let mark = if m.display_math { "$$" } else { "$" };
            run.text = format!("{mark}{}{mark}", m.literal)
        }
        V::Code(c) => {
            run.styles.push("mono");
            run.text = c.literal.clone()
        }
        V::FootnoteReference(f) => {
            run.styles.push("sup");
            run.text = format!("[{}]", f.ix)
        }
        V::Link(l) => run.url = destination(&l.url),
        V::Image(l) => {
            run.url = destination(&l.url);
            if run.url.starts_with("https://") && run.spoiler == 0 {
                run.styles.push("image");
                for field in l.title.split_whitespace() {
                    if let Some((key, value)) = field.split_once('=') {
                        if let ("width", Some(percent)) = (key, value.strip_suffix('%')) {
                            run.width_percent = percent
                                .parse::<u16>()
                                .ok()
                                .filter(|&n| n > 0)
                                .map(|n| n.min(100));
                            continue;
                        }
                        let size = value.parse::<u16>().ok().filter(|&n| n > 0);
                        match key {
                            "width" => run.width = size,
                            "height" => run.height = size,
                            _ => {}
                        }
                    }
                }
                for child in node.descendants().skip(1) {
                    if let V::Text(t) = &child.data.borrow().value {
                        run.text.push_str(t);
                    }
                }
                block.runs.push(run);
                return;
            }
            run.text = l.url.clone();
        }
        V::SpoileredText => {
            *spoilers += 1;
            run.spoiler = *spoilers
        }
        V::Emph(_) => run.styles.push("italic"),
        V::Strong(_) => run.styles.push("bold"),
        V::Strikethrough(_) => run.styles.push("strike"),
        V::Highlight => run.styles.push("mark"),
        V::Insert | V::Underline => run.styles.push("underline"),
        V::Superscript => run.styles.push("sup"),
        V::Subscript => run.styles.push("sub"),
        _ => {}
    }
    if !run.text.is_empty() {
        block.runs.push(run);
        return;
    }
    for child in node.children() {
        inline(child, run.clone(), block, spoilers)
    }
}

fn block<'a>(node: &'a AstNode<'a>, ordinal: usize) -> Block {
    let mut b = match &node.data.borrow().value {
        V::Paragraph | V::TableCell | V::Heading(_) => {
            let mut b = if let V::Heading(h) = &node.data.borrow().value {
                Block::new("heading", h.level.to_string())
            } else {
                Block::new("text", "")
            };
            inline(node, Run::default(), &mut b, &mut 0);
            if b.runs.iter().any(|r| r.styles.contains(&"image")) {
                let mut group = Block::new("group", "");
                for run in std::mem::take(&mut b.runs) {
                    if run.styles.contains(&"image") {
                        if !b.runs.is_empty() {
                            group.children.push(std::mem::take(&mut b));
                            b = Block::new("text", "");
                        }
                        group.children.push(Block {
                            runs: vec![run],
                            ..Block::new("image", "")
                        });
                    } else {
                        b.runs.push(run)
                    }
                }
                if !b.runs.is_empty() {
                    group.children.push(b);
                }
                return group;
            }
            return b;
        }
        V::HtmlBlock(h) => {
            return Block {
                runs: vec![Run::styled(h.literal.trim_end_matches('\n'), "")],
                ..Block::new("text", "")
            }
        }
        V::CodeBlock(c) => {
            let lang = c.info.split_whitespace().next().unwrap_or("");
            return Block {
                runs: highlight(c.literal.strip_suffix('\n').unwrap_or(&c.literal), lang),
                ..Block::new("code", lang)
            };
        }
        V::MathBlock(m) => {
            return Block {
                runs: vec![Run::styled(&format!("$$\n{}$$", m.literal), "")],
                ..Block::new("text", "")
            }
        }
        V::ThematicBreak(_) => return Block::new("rule", ""),
        V::BlockQuote => Block::new("quote", ""),
        V::Alert(a) => Block::new("quote", format!("{:?}", a.alert_type).to_uppercase()),
        V::BlockDirective(d) => {
            let mut words = d.info.splitn(2, char::is_whitespace);
            match words.next() {
                Some("details") => Block::new("details", words.next().unwrap_or("")),
                Some(a @ ("left" | "center" | "right" | "justify")) => Block::new("align", a),
                _ => Block::new("unknown", &d.info),
            }
        }
        V::Item(l) => Block::new(
            "item",
            if l.list_type == ListType::Ordered {
                format!("{}.", l.start)
            } else {
                "•".into()
            },
        ),
        V::TaskItem(t) => Block::new("item", if t.symbol.is_some() { "☑" } else { "☐" }),
        V::FootnoteDefinition(_) => Block::new("item", format!("[{ordinal}]")),
        V::Table(_) => Block::new("table", ""),
        V::TableRow(_) => Block::new("row", ""),
        _ => Block::new("group", ""),
    };
    let mut foot = 0;
    for child in node.children() {
        if matches!(child.data.borrow().value, V::FootnoteDefinition(_)) {
            foot += 1
        }
        b.children.push(block(child, foot));
    }
    b
}

fn document(text: &str) -> Option<Block> {
    if text.len() > MAX_SOURCE || text.is_empty() {
        return None;
    }
    if !text.contains(|c: char| c.is_ascii_punctuation())
        && !text.contains("    ")
        && !text.contains('\t')
    {
        return None;
    }
    // Reserve delimiters solely for the projection. Reject ambiguous input
    // instead of interpreting injected delimiters or entities as mentions.
    static RESERVED: LazyLock<Regex> = LazyLock::new(|| {
        Regex::new(r"(?i)[\x{e000}\x{e001}]|&#(?:0*5734[45]|x0*e00[01]);").unwrap()
    });
    if RESERVED.is_match(text) {
        return None;
    }
    let mut opts = Options::default();
    let e = &mut opts.extension;
    e.strikethrough = true;
    e.table = true;
    e.autolink = true;
    e.tasklist = true;
    e.superscript = true;
    e.footnotes = true;
    e.alerts = true;
    e.shortcodes = true;
    e.subscript = true;
    e.spoiler = true;
    e.highlight = true;
    e.insert = true;
    e.block_directive = true;
    e.cjk_friendly_emphasis = true;
    e.math_dollars = true;
    e.math_dollars_block = true;
    let arena = Arena::new();
    let normalized = compatibility(text, &opts);
    let root = parse_document(&arena, &normalized, &opts);
    let mut blocks = 0;
    let mut images = 0;
    let mut link_bytes = 0;
    for (index, node) in root.descendants().enumerate() {
        let data = node.data.borrow();
        blocks += usize::from(data.value.block());
        match &data.value {
            V::Image(_) => images += 1,
            V::Link(l) => link_bytes += l.url.len() * node.descendants().take(1537).count(),
            _ => {}
        }
        if index > 1536
            || blocks > 320
            || images > 16
            || link_bytes > 128 * 1024
            || node.ancestors().count() > 18
        {
            return None;
        }
        if let V::BlockDirective(d) = &data.value {
            if !matches!(
                d.info.split_whitespace().next(),
                Some("details" | "left" | "center" | "right" | "justify")
            ) {
                return None;
            }
        }
    }
    let doc = block(root, 0);
    if doc.children.is_empty() {
        return None;
    }
    // Keep unformatted multi-paragraph messages in the original selectable bubble.
    if doc.children.iter().all(|b| {
        b.kind == "text"
            && b.runs
                .iter()
                .all(|r| r.styles.is_empty() && r.url.is_empty() && r.spoiler == 0)
    }) {
        let rendered = doc
            .children
            .iter()
            .flat_map(|b| &b.runs)
            .flat_map(|r| r.text.chars())
            .filter(|c| !c.is_whitespace());
        if rendered.eq(text.chars().filter(|c| !c.is_whitespace())) {
            return None;
        }
    }
    Some(doc)
}

pub fn mention_targets(text: &str) -> Vec<String> {
    fn collect(b: Block, out: &mut Vec<String>) {
        out.extend(b.runs.into_iter().filter_map(|run| run.target));
        for child in b.children {
            collect(child, out);
        }
    }
    let mut targets = Vec::new();
    if let Ok(Some(doc)) = std::panic::catch_unwind(|| document(text)) {
        collect(doc, &mut targets);
    }
    targets
}

fn render(text: &str) -> Option<Vec<u8>> {
    let doc = document(text)?;
    let bytes = serde_json::to_vec(&doc.children).ok()?;
    (bytes.len() <= 512 * 1024).then_some(bytes)
}

pub fn project(text: &str) -> Vec<u8> {
    std::panic::catch_unwind(|| render(text))
        .ok()
        .flatten()
        .unwrap_or_else(|| b"[]".to_vec())
}

#[no_mangle]
pub unsafe extern "C" fn ts_chat_format(bytes: *const u8, len: usize) -> *mut std::ffi::c_char {
    if bytes.is_null() || len > MAX_SOURCE {
        return std::ptr::null_mut();
    }
    let Ok(text) = std::str::from_utf8(std::slice::from_raw_parts(bytes, len)) else {
        return std::ptr::null_mut();
    };
    std::ffi::CString::new(project(text)).unwrap().into_raw()
}
