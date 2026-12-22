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

struct LegalReader: View {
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
            }.frame(maxWidth: .infinity, alignment: .leading).padding(20).textSelection(.enabled)
        }.background(palette.background.ignoresSafeArea()).foregroundStyle(palette.text)
            .navigationBarHidden(false).navigationBarTitleDisplayMode(.inline).navigationTitle(document.title)
            .task(id: document) { reload() }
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

    static func load() -> Self? {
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
                NavigationLink {
                    LicenseDetail(row: row, catalog: catalog)
                } label: {
                    SettingsEntry(title: row.name)
                }.buttonStyle(.plain)
            }
            if !showingOthers && !catalog.others.isEmpty {
                Divider().padding(.leading, 16)
                NavigationLink {
                    ScrollView {
                        LicenseRows(catalog: catalog, showingOthers: true).padding(20)
                    }.background(palette.background.ignoresSafeArea()).foregroundStyle(palette.text)
                        .navigationTitle(L10n.string("legal_other_components"))
                        .navigationBarTitleDisplayMode(.inline)
                } label: {
                    SettingsEntry(title: L10n.string("legal_other_components"))
                }.buttonStyle(.plain)
            }
            if !showingOthers {
                let title = L10n.string("legal_third_party_notices")
                Divider().padding(.leading, 16)
                NavigationLink {
                    LicenseDetail(row: catalog.notices, catalog: catalog, title: title)
                } label: {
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
            }.padding(20).textSelection(.enabled)
        }.background(palette.background.ignoresSafeArea()).foregroundStyle(palette.text)
            .navigationTitle(title ?? row.name).navigationBarTitleDisplayMode(.inline)
    }
}
