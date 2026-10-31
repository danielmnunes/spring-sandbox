package br.com.sandbox.financeiro;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/accounts")
class AccountController {
    private final AccountService service;
    AccountController(AccountService service) { this.service = service; }
    record NewAccount(@NotBlank @Size(max = 120) String owner) {}
    record NewEntry(@NotNull Entry.Type type,
                    @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
                    @NotBlank @Size(max = 200) String description) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AccountService.AccountView create(@Valid @RequestBody NewAccount request) { return service.create(request.owner()); }
    @GetMapping("/{id}")
    AccountService.AccountView get(@PathVariable UUID id) { return service.get(id); }
    @PostMapping("/{id}/entries")
    @ResponseStatus(HttpStatus.CREATED)
    AccountService.EntryView add(@PathVariable UUID id, @Valid @RequestBody NewEntry request) {
        return service.add(id, request.type(), request.amount(), request.description());
    }
    @GetMapping("/{id}/entries")
    List<AccountService.EntryView> list(@PathVariable UUID id) { return service.list(id); }
}
