import SwiftUI

/// Filtro por categoría y rango de fechas. Se aplica a la lista y al mapa a la vez.
struct FilterSheet: View {

    let onApply: (ExpenseFilter) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var category: Category?
    @State private var useDates: Bool
    @State private var from: Date
    @State private var to: Date

    init(filter: ExpenseFilter, onApply: @escaping (ExpenseFilter) -> Void) {
        self.onApply = onApply
        _category = State(initialValue: filter.category)
        _useDates = State(initialValue: filter.from != nil || filter.to != nil)
        let today = LocalDay.today
        _from = State(initialValue: (filter.from ?? today.adding(days: -7)).date())
        _to = State(initialValue: (filter.to ?? today).date())
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(selection: $category) {
                        Text("All").tag(Category?.none)
                        ForEach(Category.allCases) { category in
                            Label {
                                Text(verbatim: category.title)
                            } icon: {
                                Image(systemName: category.systemImage)
                            }
                            .tag(Category?.some(category))
                        }
                    } label: {
                        Text("Category")
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                } header: {
                    Text("Category")
                }

                Section {
                    Toggle("Choose dates", isOn: $useDates)
                    if useDates {
                        DatePicker("From", selection: $from, displayedComponents: .date)
                        DatePicker("To", selection: $to, in: from..., displayedComponents: .date)
                    }
                } header: {
                    Text("Dates")
                }

                Section {
                    Button("Remove filter", role: .destructive) {
                        onApply(ExpenseFilter())
                        dismiss()
                    }
                }
            }
            .navigationTitle(Text("Filter expenses"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Apply") {
                        onApply(ExpenseFilter(
                            category: category,
                            from: useDates ? LocalDay(from) : nil,
                            to: useDates ? LocalDay(max(from, to)) : nil
                        ))
                        dismiss()
                    }
                }
            }
        }
    }

    /// Texto del rango de fechas, p. ej. "12 oct 2026 – 15 oct 2026".
    static func rangeText(from: LocalDay?, to: LocalDay?) -> String {
        let start = from.map(Formatters.day) ?? "…"
        let end = to.map(Formatters.day) ?? "…"
        return "\(start) – \(end)"
    }
}
