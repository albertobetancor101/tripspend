import SwiftUI

/// Selector de moneda con búsqueda por código o nombre.
struct CurrencyPicker: View {

    let currencies: [CurrencyInfo]
    let selected: String
    let onSelect: (String) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var query = ""

    private var filtered: [CurrencyInfo] {
        let text = query.trimmingCharacters(in: .whitespaces)
        guard !text.isEmpty else { return currencies }
        return currencies.filter {
            $0.code.localizedCaseInsensitiveContains(text) ||
                Formatters.currencyName($0.code, fallback: $0.name).localizedCaseInsensitiveContains(text) ||
                $0.name.localizedCaseInsensitiveContains(text)
        }
    }

    var body: some View {
        NavigationStack {
            List(filtered) { currency in
                Button {
                    onSelect(currency.code)
                    dismiss()
                } label: {
                    HStack {
                        Text(verbatim: currency.code)
                            .font(.body.monospaced().weight(.semibold))
                            .frame(minWidth: 48, alignment: .leading)
                        Text(verbatim: Formatters.currencyName(currency.code, fallback: currency.name))
                            .foregroundStyle(.secondary)
                        Spacer()
                        if currency.code == selected {
                            Image(systemName: "checkmark")
                                .foregroundStyle(.tint)
                                .accessibilityLabel(Text("Selected"))
                        }
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
            .overlay {
                if filtered.isEmpty {
                    ContentUnavailableView.search(text: query)
                }
            }
            .searchable(text: $query, prompt: Text("Search by code or name"))
            .navigationTitle(Text("Choose currency"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }
}
