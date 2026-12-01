package vn.rikkei.cinemabox.customer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {
    private final CustomerRepository customerRepository;
    public CustomerService(CustomerRepository customerRepository){
        this.customerRepository = customerRepository;
    }
    @Transactional
    public CustomerResponse create(CreateCustomerRequest request){
        if(customerRepository.existsByEmail(request.email())){
            throw new IllegalArgumentException("Email da ton tai");
        }
        Customer customer = new Customer();
        customer.setName(request.fullName());
        customer.setEmail(request.email());
        customer.setPhone(request.phone());
        String lever = (request.member_level() == null) ? "STANDARD" : request.member_level();
        customer.setMemberLevel(lever);
        customerRepository.save(customer);
        return CustomerResponse.from(customer);
    }
    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id){
        Customer customer = customerRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Khong tim thay khach hang co id la: "+id));
        return CustomerResponse.from(customer);
    }
}
