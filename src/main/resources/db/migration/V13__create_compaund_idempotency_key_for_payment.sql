alter table idempotency_keys
    add column user_id uuid;

update idempotency_keys k
set user_id = case p.type
                  when 'DEPOSIT' then to_acc.owner_id
                  else from_acc.owner_id
    end
from payments p
         join accounts from_acc on from_acc.id = p.from_account_id
         join accounts to_acc on to_acc.id = p.to_account_id
where p.id = k.payment_id;

alter table idempotency_keys alter column user_id set not null;
alter table idempotency_keys add constraint fk_idempotency_keys_user
    foreign key (user_id) references users (id);

alter table idempotency_keys drop constraint idempotency_keys_pkey;
alter table idempotency_keys add constraint pk_idempotency_keys primary key (user_id, key);