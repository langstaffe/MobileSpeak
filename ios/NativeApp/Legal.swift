import SwiftUI

enum LegalDocument: String, CaseIterable {
    case privacy = "privacy-policy"
    case terms = "terms-of-use"
    case licenses

    var title: String {
        switch self {
        case .privacy: return L10n.string("legal_privacy")
        case .terms: return L10n.string("legal_terms")
        case .licenses: return L10n.string("legal_licenses")
        }
    }

    func load() -> [String]? {
        guard let url = Bundle.main.url(forResource: rawValue, withExtension: "md", subdirectory: "legal/en"),
              let text = try? String(contentsOf: url, encoding: .utf8) else { return nil }
        let lines = text.split(whereSeparator: \.isNewline)
            .map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        guard lines.first == (self == .privacy ? "# Privacy Policy" : "# Terms of Use"),
              lines.dropFirst().first?.hasPrefix("Last updated: ") == true,
              lines.last?.hasPrefix("<mailto:") == true, lines.last?.hasSuffix(">") == true else { return nil }
        var section = 0
        for (index, line) in lines.enumerated() where line.hasPrefix("## ") {
            section += 1
            guard line.hasPrefix("## \(section). "), index + 1 < lines.count,
                  !lines[index + 1].hasPrefix("## ") else { return nil }
        }
        guard section > 1, lines.dropLast().last == "## \(section). Contact Us" else { return nil }
        return Array(lines.dropFirst())
    }
}

// One path for the native compact stack and the stack inside the settings pane.
enum SettingsStep: Hashable {
    case document(LegalDocument)
    case otherComponents
    case component(String)

    var paneTitle: String {
        switch self {
        case .document(let document): return document.title
        case .otherComponents: return L10n.string("legal_other_components")
        case .component(let name):
            return name == LicenseCatalog.load()?.notices.name ? L10n.string("legal_third_party_notices") : name
        }
    }
}

struct SettingsControls {
    let leading: AnyView
    let trailing: AnyView?
}

struct SettingsContext {
    let path: Binding<[SettingsStep]>
    let controls: SettingsControls?
    var tablet = false
    let positions: PaneScrollPositions
    let key: String
    let interacted: () -> Void
    var depth = 0
}

private struct SettingsContextKey: EnvironmentKey {
    static let defaultValue: SettingsContext? = nil
}

extension EnvironmentValues {
    var settingsContext: SettingsContext? {
        get { self[SettingsContextKey.self] }
        set { self[SettingsContextKey.self] = newValue }
    }
}

struct SettingsToolbar: ViewModifier {
    @Environment(\.settingsContext) private var context

    func body(content: Content) -> some View {
        Group {
            if context?.tablet == true {
                content.navigationBarHidden(true)
            } else if let controls = context?.controls {
                content.toolbar {
                    ToolbarItem(placement: .navigationBarLeading) { controls.leading }
                    ToolbarItem(placement: .navigationBarTrailing) { controls.trailing }
                }
            } else {
                content
            }
        }
        .background {
            if let context, context.depth > 0 || context.key == HomeNavigation.Settings.about.rawValue {
                SettingsPathLink(context: context)
            }
        }
        .simultaneousGesture(TapGesture().onEnded { context?.interacted() })
        .simultaneousGesture(DragGesture(minimumDistance: 8).onChanged { _ in context?.interacted() })
    }
}

// Keep a single native push per level outside lazy rows. A component can
// be well offscreen when the split or compact host is reconstructed.
private struct SettingsPathLink: View {
    let context: SettingsContext
    @State private var mounted = false

    private var next: SettingsStep? {
        let path = context.path.wrappedValue
        return path.indices.contains(context.depth) ? path[context.depth] : nil
    }

    var body: some View {
        NavigationLink(isActive: Binding(get: { mounted && next != nil }, set: { showing in
            guard mounted, !showing, next != nil else { return }
            context.path.wrappedValue = Array(context.path.wrappedValue.prefix(context.depth))
        })) {
            if let next {
                SettingsStepPage(step: next)
                    .modifier(SettingsToolbar())
                    .environment(\.settingsContext, SettingsContext(path: context.path, controls: context.controls, tablet: context.tablet,
                        positions: context.positions, key: context.key + "/\(next)",
                        interacted: context.interacted, depth: context.depth + 1))
            }
        } label: { EmptyView() }
        .accessibilityHidden(true)
        .background(SettingsLevel(ready: $mounted).allowsHitTesting(false))
    }
}

// NavigationView can send a spurious pop if another link activates while
// its parent is still pushing. Wait for the real container transition.
private struct SettingsLevel: UIViewControllerRepresentable {
    @Binding var ready: Bool
    func makeUIViewController(context: Context) -> Level { Level() }
    func updateUIViewController(_ level: Level, context: Context) {
        level.onReady = {
            guard !ready else { return }
            var transaction = Transaction()
            transaction.disablesAnimations = true
            withTransaction(transaction) { ready = true }
        }
    }
    final class Level: UIViewController {
        var onReady: (() -> Void)?
        override func viewDidAppear(_ animated: Bool) {
            super.viewDidAppear(animated)
            DispatchQueue.main.async { [weak self] in self?.onReady?() }
        }
    }
}

struct SettingsLink<Label: View>: View {
    @Environment(\.settingsContext) private var context
    let step: SettingsStep
    @ViewBuilder let label: () -> Label

    var body: some View {
        if let context {
            Button {
                guard context.path.wrappedValue.count == context.depth else { return }
                context.path.wrappedValue.append(step)
            } label: { label() }
        } else {
            NavigationLink { SettingsStepPage(step: step) } label: { label() }
        }
    }
}

private struct SettingsStepPage: View {
    @Environment(\.appPalette) private var palette
    let step: SettingsStep

    var body: some View {
        switch step {
        case .document(let document):
            LegalReader(document: document)
        case .otherComponents:
            if let catalog = LicenseCatalog.load() {
                ScrollView {
                    LicenseRows(catalog: catalog, showingOthers: true).settingsContent(maxWidth: 760)
                }.background(palette.background.ignoresSafeArea()).foregroundStyle(palette.text)
                    .navigationTitle(L10n.string("legal_other_components"))
                    .navigationBarTitleDisplayMode(.inline)
            }
        case .component(let name):
            if let catalog = LicenseCatalog.load(),
               let row = (catalog.primary + catalog.others + [catalog.notices]).first(where: { $0.name == name }) {
                LicenseDetail(row: row, catalog: catalog,
                              title: name == catalog.notices.name ? L10n.string("legal_third_party_notices") : nil)
            }
        }
    }
}

private struct SettingsContent: ViewModifier {
    @Environment(\.settingsContext) private var context
    let maxWidth: CGFloat

    func body(content: Content) -> some View {
        content.frame(maxWidth: maxWidth).padding(20).frame(maxWidth: .infinity)
            .background {
                if let context {
                    PaneScrollAnchor(positions: context.positions, key: context.key)
                        .allowsHitTesting(false).accessibilityHidden(true)
                }
            }
    }
}

extension View {
    func settingsContent(maxWidth: CGFloat = 640) -> some View {
        modifier(SettingsContent(maxWidth: maxWidth))
    }
}

struct LegalReader: View {
    @Environment(\.settingsContext) private var settingsContext
    @Environment(\.appPalette) private var palette
    let document: LegalDocument
    @State private var catalog: LicenseCatalog?
    @State private var lines: [String]?
    @Environment(\.openURL) private var openURL
    @State private var failedLink: URL?
    @State private var failed = false

    private func reload() {
        if document == .licenses {
            catalog = LicenseCatalog.load()
            failed = catalog == nil
            return
        }
        lines = document.load()
        failed = lines == nil
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if let catalog {
                    LicenseRows(catalog: catalog)
                } else if let lines {
                    ForEach(lines.indices, id: \.self) { index in
                        let line = lines[index]
                        if line.hasPrefix("## ") {
                            Text(String(line.dropFirst(3))).font(.headline).padding(.top, 12)
                                .accessibilityAddTraits(.isHeader)
                        } else if line.hasPrefix("<"), line.hasSuffix(">"),
                                  let url = URL(string: String(line.dropFirst().dropLast())),
                                  url.scheme == "https" || url.scheme == "mailto" {
                            let label = AttributedString(url.absoluteString.replacingOccurrences(of: "mailto:", with: ""))
                            if failedLink == url {
                                Text(L10n.string("legal_link_error"))
                                Text(label)
                            } else {
                                Text(link(label, to: url))
                                    .environment(\.openURL, OpenURLAction { destination in
                                        openURL(destination) { opened in
                                            failedLink = opened ? nil : destination
                                        }
                                        return .handled
                                    })
                            }
                        } else {
                            Text(verbatim: line).lineSpacing(3)
                        }
                    }
                } else if failed {
                    Text(L10n.string("legal_load_error"))
                    retryButton
                } else {
                    ProgressView()
                }
            }.frame(maxWidth: .infinity, alignment: .leading).settingsContent(maxWidth: 760).textSelection(.enabled)
        }.background(palette.background.ignoresSafeArea()).foregroundStyle(palette.text)
            .navigationBarHidden(settingsContext?.tablet == true).navigationBarTitleDisplayMode(.inline).navigationTitle(document.title)
            .task(id: document) { if lines == nil && catalog == nil && !failed { reload() } }
    }

    private func link(_ label: AttributedString, to url: URL) -> AttributedString {
        var result = label
        result.link = url
        result.underlineStyle = .single
        return result
    }

    private var retryButton: some View {
        Button(action: reload) {
            Text(L10n.string("files_retry")).fontWeight(.semibold)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .padding(8).frame(maxWidth: .infinity, minHeight: 48)
                .foregroundStyle(palette.onFill).background(palette.fill).cornerRadius(12)
        }.buttonStyle(.plain)
    }
}

private struct LicenseCatalog: Decodable {
    struct Component: Decodable {
        let name: String
        let sections: [Notice]
    }
    struct Notice: Decodable {
        let id: Int
    }
    let primary: [Component]
    let others: [Component]
    let notices: Component
    let texts: [[String]]

    // The catalog is immutable for the lifetime of this app version.
    private static let bundled = decode()
    static func load() -> Self? { bundled ?? decode() }

    private static func decode() -> Self? {
        guard let url = Bundle.main.url(forResource: "licenses", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let catalog = try? JSONDecoder().decode(Self.self, from: data),
              !catalog.primary.isEmpty,
              (catalog.primary + catalog.others + [catalog.notices]).allSatisfy({ row in
                  !row.sections.isEmpty && row.sections.allSatisfy { catalog.texts.indices.contains($0.id) }
              }) else { return nil }
        return catalog
    }
}

private struct LicenseRows: View {
    @Environment(\.appPalette) private var palette
    let catalog: LicenseCatalog

    var showingOthers = false

    var body: some View {
        let rows = showingOthers ? catalog.others : catalog.primary
        LazyVStack(spacing: 0) {
            ForEach(rows, id: \.name) { row in
                if row.name != rows.first?.name { Divider().padding(.leading, 16) }
                SettingsLink(step: .component(row.name)) {
                    SettingsEntry(title: row.name)
                }.buttonStyle(.plain)
            }
            if !showingOthers && !catalog.others.isEmpty {
                Divider().padding(.leading, 16)
                SettingsLink(step: .otherComponents) {
                    SettingsEntry(title: L10n.string("legal_other_components"))
                }.buttonStyle(.plain)
            }
            if !showingOthers {
                let title = L10n.string("legal_third_party_notices")
                Divider().padding(.leading, 16)
                SettingsLink(step: .component(catalog.notices.name)) {
                    SettingsEntry(title: title)
                }.buttonStyle(.plain)
            }
        }.background(palette.card).clipShape(RoundedRectangle(cornerRadius: palette.cardRadius))
    }
}

private struct LicenseDetail: View {
    @Environment(\.appPalette) private var palette
    let row: LicenseCatalog.Component
    let catalog: LicenseCatalog

    var title: String?

    private enum Block {
        case divider
        case paragraph(String)
    }

    var body: some View {
        // Give each paragraph one stable lazy row, even across long notices.
        let blocks = row.sections.enumerated().flatMap { index, notice -> [Block] in
            var result: [Block] = index == 0 ? [] : [.divider]
            result.append(contentsOf: catalog.texts[notice.id].map(Block.paragraph))
            return result
        }
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                ForEach(blocks.indices, id: \.self) { index in
                    switch blocks[index] {
                    case .divider: Divider()
                    case .paragraph(let text):
                        Text(verbatim: text).lineSpacing(3)
                    }
                }
            }.settingsContent(maxWidth: 760).textSelection(.enabled)
        }.background(palette.background.ignoresSafeArea()).foregroundStyle(palette.text)
            .navigationTitle(title ?? row.name).navigationBarTitleDisplayMode(.inline)
    }
}
