alter table payments
    add column initiated_by uuid;

update payments p
set initiated_by = k.user_id
from idempotency_keys k
where k.payment_id = p.id;

update payments p
set initiated_by = case p.type
                       when 'DEPOSIT' then to_acc.owner_id
                       else from_acc.owner_id
    end
from accounts from_acc, accounts to_acc
where from_acc.id = p.from_account_id
  and to_acc.id = p.to_account_id
  and p.initiated_by is null;

alter table payments
    alter column initiated_by set not null;

alter table payments
    add constraint fk_payments_initiated_by
        foreign key (initiated_by) references users (id);