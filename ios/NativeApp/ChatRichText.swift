import SwiftUI
import ImageIO

private struct ChatRun: Decodable {
    let text: String
    let styles: Set<String>
    let url: String
    let spoiler: Int
    let width, height, widthPercent: Int?
}

private struct ChatBlock: Decodable {
    let kind, meta: String
    let runs: [ChatRun]
    let children: [ChatBlock]
}

// Messages are immutable. Avoid reparsing the visible history on each session snapshot.
private final class ChatDocument {
    let blocks: [ChatBlock]
    init(_ blocks: [ChatBlock]) { self.blocks = blocks }
    private static let cache: NSCache<NSData, ChatDocument> = {
        let result = NSCache<NSData, ChatDocument>()
        result.countLimit = 256
        result.totalCostLimit = 2 * 1024 * 1024
        return result
    }()

    static func parse(_ text: String) -> [ChatBlock] {
        let bytes = Data(text.utf8)
        guard !bytes.isEmpty, bytes.count <= 16384 else { return [] }
        if let value = cache.object(forKey: bytes as NSData) { return value.blocks }
        return bytes.withUnsafeBytes { buffer in
            guard let ptr = ts_chat_format(buffer.bindMemory(to: UInt8.self).baseAddress, bytes.count) else { return [] }
            defer { ts_free(ptr) }
            let data = Data(bytes: ptr, count: strlen(ptr))
            let result = (try? JSONDecoder().decode([ChatBlock].self, from: data)) ?? []
            cache.setObject(ChatDocument(result), forKey: bytes as NSData, cost: bytes.count + data.count)
            return result
        }
    }
}

struct ChatMessageBody: View {
    let message: ChatMessage
    let width: CGFloat
    @ScaledMetric(relativeTo: .body) private var bodySize = 17.0
    @Environment(\.appPalette) private var palette
    @Environment(\.locale) private var locale

    var body: some View {
        let blocks = ChatDocument.parse(message.text)
        if blocks.isEmpty {
            TimedMessage(message: message, width: width).fixedSize()
        } else {
            let date = Date(timeIntervalSince1970: Double(message.timestamp) / 1000)
            let ink = message.own ? palette.onFill : palette.text
            Group {
                if let text = compactText(blocks, ink: ink) {
                    TimedMessage(styledText: text, message: message, width: width).fixedSize()
                } else {
                    VStack(alignment: .leading, spacing: 6) {
                        ChatBlocks(blocks: blocks, width: max(1, width - 24), ink: ink)
                        Text(date.formatted(.dateTime.hour(.twoDigits(amPM: .abbreviated)).minute(.twoDigits)))
                            .font(.caption).foregroundStyle(palette.messageTime(own: message.own))
                            .frame(maxWidth: .infinity, alignment: .trailing)
                            .accessibilityLabel(date.formatted(Date.FormatStyle(date: .long, time: .shortened).locale(locale)))
                    }
                    .environment(\.ownChatMessage, message.own)
                    .foregroundStyle(ink)
                    .padding(.horizontal, 12).padding(.vertical, 9)
                    .frame(width: width).fixedSize(horizontal: false, vertical: true)
                }
            }
            .accessibilityHint(message.mention == nil ? "" : L10n.string("mentions"))
            .contentShape(Rectangle())
            .contextMenu {
                Button(L10n.string("chat_copy_raw")) { UIPasteboard.general.string = message.text }
            }
            .id(message.id)
        }
    }

    private func compactText(_ blocks: [ChatBlock], ink: Color) -> NSAttributedString? {
        guard blocks.count == 1, let block = blocks.first, block.kind == "text",
              block.runs.contains(where: { $0.styles.contains("mention") }),
              block.runs.allSatisfy({ $0.url.isEmpty && $0.spoiler == 0 &&
                  ($0.styles.isEmpty || $0.styles == ["mention", "bold"]) }) else { return nil }
        let result = NSMutableAttributedString()
        for run in block.runs {
            let mention = run.styles.contains("mention")
            result.append(NSAttributedString(string: run.text, attributes: [
                .font: UIFont.systemFont(ofSize: bodySize, weight: mention ? .bold : .regular),
                .foregroundColor: UIColor(mention && !message.own ? palette.selectionMark : ink)
            ]))
        }
        return result
    }
}

private struct ChatBlocks: View {
    let blocks: [ChatBlock]
    let width: CGFloat
    let ink: Color
    var alignment: String = "left"

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(blocks.indices, id: \.self) { i in
                ChatBlockView(block: blocks[i], width: width, ink: ink, alignment: alignment)
            }
        }.frame(width: width, alignment: .leading)
    }
}

private struct ChatBlockView: View {
    let block: ChatBlock
    let width: CGFloat
    let ink: Color
    let alignment: String
    @Environment(\.appPalette) private var palette
    @State private var expanded = false
    @State private var revealed = Set<Int>()

    private var calloutColor: Color {
        switch block.meta {
        case "WARNING", "CAUTION": return palette.warning
        case "TIP": return palette.green
        default: return palette.selectionMark
        }
    }

    var body: some View {
        switch block.kind {
        case "text", "heading":
            ChatParagraph(block: block, width: width, ink: ink, alignment: alignment, revealed: $revealed)
                .fixedSize(horizontal: false, vertical: true)
        case "rule":
            Rectangle().fill(ink.opacity(0.3)).frame(height: 1)
        case "item":
            HStack(alignment: .top, spacing: 4) {
                Text(verbatim: block.meta).font(.body).frame(width: 32, alignment: .trailing)
                ChatBlocks(blocks: block.children, width: max(1, width - 36), ink: ink, alignment: alignment)
            }
        case "quote":
            VStack(alignment: .leading, spacing: 4) {
                if !block.meta.isEmpty {
                    Text(verbatim: block.meta).font(.caption.bold()).foregroundStyle(calloutColor)
                }
                ChatBlocks(blocks: block.children, width: max(1, width - 20), ink: palette.text)
            }
            .foregroundStyle(palette.text).padding(.vertical, 6).padding(.horizontal, 10)
            .background(palette.background)
            .overlay(alignment: .leading) { Rectangle().fill(calloutColor).frame(width: 3) }
        case "code":
            ChatCode(block: block)
        case "details":
            VStack(alignment: .leading, spacing: 4) {
                Button { expanded.toggle() } label: {
                    Text(verbatim: [block.meta, L10n.string(expanded ? "chat_collapse" : "chat_expand")]
                        .filter { !$0.isEmpty }.joined(separator: " · "))
                        .font(.subheadline.bold()).underline().frame(minHeight: 44)
                }.buttonStyle(.plain)
                if expanded { ChatBlocks(blocks: block.children, width: width, ink: ink) }
            }
        case "table":
            ScrollView(.horizontal, showsIndicators: true) {
                VStack(alignment: .leading, spacing: 1) {
                    ForEach(block.children.indices, id: \.self) { i in
                        let cells = block.children[i].children
                        HStack(alignment: .top, spacing: 1) {
                            ForEach(cells.indices, id: \.self) { j in
                                ChatBlockView(block: cells[j], width: 120, ink: palette.text, alignment: "left")
                                    .padding(8)
                            }
                        }
                        .background(i == 0 ? palette.selected : palette.card)
                        .background(palette.card)
                    }
                }.background(palette.border).padding(1).background(palette.border).background(palette.card)
            }
        case "image":
            if let run = block.runs.first, let url = URL(string: run.url), url.scheme == "https" {
                ChatRemoteImage(run: run, url: url, width: width)
            }
        default:
            ChatBlocks(blocks: block.children, width: width, ink: ink,
                       alignment: block.kind == "align" ? block.meta : alignment)
        }
    }
}

private extension EnvironmentValues {
    @Entry var ownChatMessage = false
}

private struct ChatParagraph: UIViewRepresentable {
    @Environment(\.ownChatMessage) private var ownMessage
    let block: ChatBlock
    let width: CGFloat
    let ink: Color
    let alignment: String
    @Binding var revealed: Set<Int>
    @ScaledMetric private var size = 17.0
    @Environment(\.appPalette) private var palette

    final class Paragraph: UITextView, UITextViewDelegate {
        var reveal: ((Int) -> Void)?
        var limit: CGFloat = 0
        override var intrinsicContentSize: CGSize {
            CGSize(width: limit, height: ceil(sizeThatFits(CGSize(width: max(1, limit), height: .greatestFiniteMagnitude)).height))
        }
        func textView(_ textView: UITextView, shouldInteractWith url: URL, in characterRange: NSRange,
                      interaction: UITextItemInteraction) -> Bool {
            if url.scheme == "ms-spoiler" {
                if interaction == .invokeDefaultAction, let index = Int(url.lastPathComponent) { reveal?(index) }
                return false
            }
            return true
        }
    }
    func makeUIView(context: Context) -> Paragraph {
        let view = Paragraph()
        view.isEditable = false
        view.isScrollEnabled = false
        view.backgroundColor = .clear
        view.textContainerInset = .zero
        view.textContainer.lineFragmentPadding = 0
        view.delegate = view
        return view
    }

    func updateUIView(_ view: Paragraph, context: Context) {
        view.reveal = { revealed.insert($0) }
        let text = NSMutableAttributedString()
        let paragraph = NSMutableParagraphStyle()
        switch alignment {
        case "center": paragraph.alignment = .center
        case "right": paragraph.alignment = .right
        case "justify": paragraph.alignment = .justified
        default: paragraph.alignment = .left
        }
        let heading = Int(block.meta) ?? 0
        let base = size * CGFloat([17, 26, 23, 21, 19, 18, 17][min(6, max(0, heading))]) / 17
        var hidden = Set<Int>()
        for run in block.runs {
            let s = run.styles
            let secret = run.spoiler > 0 && !revealed.contains(run.spoiler)
            if secret && !hidden.insert(run.spoiler).inserted { continue }
            let raised = s.contains("sup"), lowered = s.contains("sub")
            let pt = base * (raised || lowered ? 0.75 : s.contains("mono") ? 0.9 : 1)
            let weight: UIFont.Weight = heading > 0 || s.contains("bold") ? .bold : .regular
            var font = s.contains("mono") ? UIFont.monospacedSystemFont(ofSize: pt, weight: weight) : UIFont.systemFont(ofSize: pt, weight: weight)
            if s.contains("italic"), let descriptor = font.fontDescriptor.withSymbolicTraits(font.fontDescriptor.symbolicTraits.union(.traitItalic)) {
                font = UIFont(descriptor: descriptor, size: pt)
            }
            var attributes: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: UIColor(ink), .paragraphStyle: paragraph]
            if s.contains("mention"), !ownMessage { attributes[.foregroundColor] = UIColor(palette.selectionMark) }
            if raised || lowered { attributes[.baselineOffset] = base * (raised ? 0.35 : -0.18) }
            if s.contains("underline") { attributes[.underlineStyle] = 1 }
            if s.contains("strike") { attributes[.strikethroughStyle] = 1 }
            if s.contains("mono") || secret { attributes[.backgroundColor] = UIColor(ink.opacity(0.13)) }
            if s.contains("mark") { attributes[.backgroundColor] = UIColor(palette.warning.opacity(0.28)) }
            if secret { attributes[.link] = URL(string: "ms-spoiler:/\(run.spoiler)") }
            else if !run.url.isEmpty { attributes[.link] = URL(string: run.url) }
            text.append(NSAttributedString(string: secret ? L10n.string("chat_reveal") : run.text, attributes: attributes))
        }
        view.linkTextAttributes = [.foregroundColor: UIColor(ink), .underlineStyle: 1]
        if view.limit != width || view.attributedText != text {
            view.limit = width
            view.attributedText = text
            view.invalidateIntrinsicContentSize()
        }
    }
}

private struct ChatCode: View {
    let block: ChatBlock
    @Environment(\.appPalette) private var palette
    @State private var expanded = false
    @State private var copied = false
    @ScaledMetric(relativeTo: .footnote) private var size = 13.0

    private func highlighted(_ limit: Int) -> AttributedString {
        var result = AttributedString()
        var remaining = limit
        for run in block.runs where remaining > 0 {
            let part = String(decoding: run.text.utf8.prefix(remaining), as: UTF8.self)
            remaining -= part.utf8.count
            var span = AttributedString(part)
            switch run.styles.first {
            case "keyword": span.foregroundColor = palette.selectionMark
            case "function": span.foregroundColor = palette.text; span.inlinePresentationIntent = .stronglyEmphasized
            case "number": span.foregroundColor = palette.warning
            case "string": span.foregroundColor = palette.green
            case "comment": span.foregroundColor = palette.muted
            default: break
            }
            result.append(span)
        }
        return result
    }

    var body: some View {
        let source = block.runs.map(\.text).joined()
        let lines = source.components(separatedBy: "\n")
        let count = expanded || lines.count <= 16 ? lines.count : 12
        let limit = lines.prefix(count).joined(separator: "\n").utf8.count
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text(verbatim: block.meta.uppercased()).font(.caption.bold()).lineLimit(1).foregroundStyle(palette.muted)
                Spacer(minLength: 4)
                Button {
                    UIPasteboard.general.string = source
                    copied = true
                } label: {
                    Text(L10n.string(copied ? "chat_copied" : "chat_copy_code")).font(.footnote.bold())
                        .frame(minHeight: 44).contentShape(Rectangle())
                }.buttonStyle(.plain).layoutPriority(1)
                    .task(id: copied) {
                        guard copied else { return }
                        try? await Task.sleep(nanoseconds: 1_500_000_000)
                        copied = false
                    }
            }.padding(.horizontal, 10)
            ScrollView(.horizontal, showsIndicators: true) {
                HStack(alignment: .top, spacing: 12) {
                    Text(verbatim: (1...count).map(String.init).joined(separator: "\n"))
                        .multilineTextAlignment(.trailing).foregroundStyle(palette.muted).accessibilityHidden(true)
                    Text(highlighted(limit)).textSelection(.enabled)
                }.font(.system(size: size, design: .monospaced)).fixedSize().padding(.horizontal, 10).padding(.bottom, 10)
            }
            if lines.count > 16 {
                Button { expanded.toggle() } label: {
                    Text(L10n.string(expanded ? "chat_collapse" : "chat_expand")).font(.footnote.bold())
                        .frame(maxWidth: .infinity, minHeight: 44)
                }.buttonStyle(.plain)
            }
        }.foregroundStyle(palette.text).background(palette.background).clipShape(RoundedRectangle(cornerRadius: 9))
    }
}

// Only fetch a tapped HTTPS image. Never send account cookies or follow redirects.
private final class ChatImageRequest: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }

    func load(_ url: URL) async throws -> UIImage {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.httpShouldSetCookies = false
        configuration.urlCredentialStorage = nil
        configuration.timeoutIntervalForRequest = 12
        let session = URLSession(configuration: configuration, delegate: self, delegateQueue: nil)
        defer { session.invalidateAndCancel() }
        let (bytes, response) = try await session.bytes(from: url)
        let maxBytes = 5 * 1024 * 1024
        guard (response as? HTTPURLResponse)?.statusCode == 200, response.expectedContentLength <= maxBytes,
              response.mimeType?.hasPrefix("image/") == true else { throw URLError(.badServerResponse) }
        var data = Data()
        for try await byte in bytes {
            guard data.count < maxBytes else { throw URLError(.dataLengthExceedsMaximum) }
            data.append(byte)
        }
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              let thumbnail = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceCreateThumbnailWithTransform: true,
                kCGImageSourceThumbnailMaxPixelSize: 1280,
                kCGImageSourceShouldCacheImmediately: true
              ] as CFDictionary) else { throw URLError(.cannotDecodeContentData) }
        return UIImage(cgImage: thumbnail)
    }
}

private struct ChatRemoteImage: View {
    let run: ChatRun
    let url: URL
    let width: CGFloat
    @State private var loading = false
    @State private var failed = false
    @State private var image: UIImage?

    var body: some View {
        if let image {
            Image(uiImage: image).resizable().scaledToFit()
                .frame(maxWidth: min(width * CGFloat(run.widthPercent ?? 100) / 100, CGFloat(run.width ?? 640)), maxHeight: min(480, CGFloat(run.height ?? 480)))
                .accessibilityLabel(run.text.isEmpty ? url.host ?? "" : run.text)
        } else if loading {
            ProgressView().frame(minHeight: 44).task {
                defer { loading = false }
                do { image = try await ChatImageRequest().load(url) }
                catch { failed = !Task.isCancelled }
            }
        } else {
            Button { loading = true } label: {
                Text(verbatim: [L10n.string(failed ? "files_retry" : "chat_load_image"), url.host ?? "", run.text]
                    .filter { !$0.isEmpty }.joined(separator: " · "))
                    .font(.subheadline).underline().frame(minHeight: 44)
            }.buttonStyle(.plain)
        }
    }
}
