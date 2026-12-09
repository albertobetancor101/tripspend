import SwiftUI

/// Pestaña Gastos: lista agrupada por día, total del viaje, filtro y acceso al detalle.
struct ExpenseListView: View {

    let container: AppContainer
    @State private var viewModel: ExpenseListViewModel
    @State private var showingForm = false
    @State private var showingFilter = false

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: container.makeListViewModel())
    }

    var body: some View {
        NavigationStack {
            content
                .navigationTitle(Text("Expenses"))
                .navigationDestination(for: UUID.self) { id in
                    ExpenseDetailView(container: container, id: id)
                }
                .toolbar {
                    ToolbarItem(placement: .topBarLeading) {
                        Button {
                            showingFilter = true
                        } label: {
                            Label {
                                Text(viewModel.filter.isActive ? "Filter (active)" : "Filter")
                            } icon: {
                                Image(systemName: viewModel.filter.isActive
                                      ? "line.3.horizontal.decrease.circle.fill"
                                      : "line.3.horizontal.decrease.circle")
                            }
                        }
                    }
                    ToolbarItem(placement: .primaryAction) {
                        Button {
                            showingForm = true
                        } label: {
                            Label("Add expense", systemImage: "plus")
                        }
                    }
                }
                .sheet(isPresented: $showingForm) {
                    ExpenseFormView(viewModel: container.makeFormViewModel()) { message in
                        viewModel.message = message
                    }
                }
                .sheet(isPresented: $showingFilter) {
                    FilterSheet(filter: viewModel.filter) { viewModel.filter = $0 }
                        .presentationDetents([.medium, .large])
                }
                .alert(
                    Text(viewModel.message ?? ""),
                    isPresented: Binding(
                        get: { viewModel.message != nil },
                        set: { if !$0 { viewModel.message = nil } }
                    )
                ) {
                    Button("OK", role: .cancel) {}
                }
        }
        // Recarga cada vez que cambian los datos (también si se guardan desde otra pestaña).
        .task(id: viewModel.changes.revision) { viewModel.load() }
    }

    @ViewBuilder
    private var content: some View {
        switch viewModel.loadState {
        case .loading:
            ProgressView("Loading…")
        case .failed:
            ContentUnavailableView {
                Label("The expenses could not be read.", systemImage: "exclamationmark.triangle")
            } actions: {
                Button("Retry") { viewModel.load() }
            }
        case .loaded where viewModel.expenses.isEmpty:
            ContentUnavailableView {
                Label("No expenses yet", systemImage: "creditcard")
            } description: {
                Text("Add your first expense or load the sample trip from Settings.")
            } actions: {
                Button("Add expense") { showingForm = true }
                    .buttonStyle(.borderedProminent)
            }
        case .loaded:
            expenseList
        }
    }

    private var expenseList: some View {
        List {
            Section {
                SummaryCard(
                    summary: viewModel.summary,
                    isFiltered: viewModel.filter.isActive,
                    pendingTotal: viewModel.pendingTotalCount,
                    isConverting: viewModel.isConverting
                ) {
                    Task { await viewModel.convertPending() }
                }
                if viewModel.filter.isActive {
                    ActiveFilterRow(filter: viewModel.filter) { viewModel.clearFilter() }
                }
            }

            if viewModel.groups.isEmpty {
                Section {
                    ContentUnavailableView {
                        Label("No expenses match the filter", systemImage: "line.3.horizontal.decrease.circle")
                    } description: {
                        Text("Change or remove the filter to see more expenses.")
                    }
                }
            }

            ForEach(viewModel.groups) { group in
                Section {
                    ForEach(group.expenses) { expense in
                        NavigationLink(value: expense.id) {
                            ExpenseRow(expense: expense, baseCurrency: viewModel.baseCurrency)
                        }
                        .swipeActions {
                            Button(role: .destructive) {
                                viewModel.delete(expense)
                            } label: {
                                Label("Delete", systemImage: "trash")
                            }
                        }
                    }
                } header: {
                    DayHeader(group: group, baseCurrency: viewModel.baseCurrency)
                }
            }
        }
        .listStyle(.insetGrouped)
    }
}

// MARK: - Piezas de la lista

private struct SummaryCard: View {
    let summary: ExpenseSummary
    let isFiltered: Bool
    let pendingTotal: Int
    let isConverting: Bool
    let onConvert: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(isFiltered ? "Total with filter" : "Trip total")
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Text(verbatim: Formatters.money(summary.total, currency: summary.baseCurrency))
                .font(.largeTitle.bold())
                .minimumScaleFactor(0.6)
                .lineLimit(1)
            Text("\(summary.convertedCount) expenses")
                .font(.footnote)
                .foregroundStyle(.secondary)

            if summary.pendingCount > 0 {
                Label {
                    Text("\(summary.pendingCount) pending expenses are not included.")
                } icon: {
                    Image(systemName: "clock.badge.exclamationmark")
                }
                .font(.footnote)
                .foregroundStyle(.orange)
            }

            if pendingTotal > 0 {
                Button(action: onConvert) {
                    if isConverting {
                        HStack {
                            ProgressView()
                            Text("Converting…")
                        }
                    } else {
                        Label("Convert pending", systemImage: "arrow.triangle.2.circlepath")
                    }
                }
                .buttonStyle(.bordered)
                .disabled(isConverting)
            }
        }
        .padding(.vertical, 4)
        .accessibilityElement(children: .contain)
    }
}

private struct ActiveFilterRow: View {
    let filter: ExpenseFilter
    let onClear: () -> Void

    var body: some View {
        HStack {
            Image(systemName: "line.3.horizontal.decrease.circle.fill")
                .foregroundStyle(.tint)
                .accessibilityHidden(true)
            VStack(alignment: .leading) {
                if let category = filter.category {
                    Text("Category: \(category.title)")
                }
                if filter.from != nil || filter.to != nil {
                    Text(verbatim: FilterSheet.rangeText(from: filter.from, to: filter.to))
                }
            }
            .font(.footnote)
            Spacer()
            Button("Remove filter", action: onClear)
                .font(.footnote)
                .buttonStyle(.borderless)
        }
    }
}

private struct DayHeader: View {
    let group: DayGroup
    let baseCurrency: String

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: Formatters.longDay(group.date))
            Text("Day total: \(Formatters.money(group.subtotal, currency: baseCurrency))")
                .font(.caption)
                .textCase(nil)
        }
    }
}

/// Fila de un gasto: icono y texto de la categoría, importe pagado y convertido (o "Pendiente").
struct ExpenseRow: View {
    let expense: Expense
    let baseCurrency: String

    var body: some View {
        HStack(spacing: 12) {
            CategoryBadge(category: expense.category)
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: expense.concept)
                    .font(.body)
                Text(verbatim: expense.category.title)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if let place = expense.placeName, !place.isEmpty {
                    Label {
                        Text(verbatim: place)
                    } icon: {
                        Image(systemName: "mappin.and.ellipse")
                    }
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                }
            }
            Spacer(minLength: 8)
            VStack(alignment: .trailing, spacing: 2) {
                Text(verbatim: Formatters.money(expense.amount, currency: expense.currency))
                    .font(.body.monospacedDigit())
                if let converted = expense.amountInBase, expense.isConverted {
                    if expense.currency != expense.baseCurrency {
                        Text(verbatim: "≈ " + Formatters.money(converted, currency: expense.baseCurrency))
                            .font(.caption.monospacedDigit())
                            .foregroundStyle(.secondary)
                    }
                } else {
                    PendingBadge()
                }
            }
        }
        .accessibilityElement(children: .combine)
    }
}

/// Marca de gasto pendiente de conversión (texto e icono, no solo color).
struct PendingBadge: View {
    var body: some View {
        Label("Pending", systemImage: "clock")
            .font(.caption2.weight(.semibold))
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(Color.orange.opacity(0.18), in: Capsule())
            .foregroundStyle(.orange)
    }
}
