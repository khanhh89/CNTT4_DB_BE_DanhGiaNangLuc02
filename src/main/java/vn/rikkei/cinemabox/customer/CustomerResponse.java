package vn.rikkei.cinemabox.customer;

public record CustomerResponse(
    Long id,
    String fullName,
    String email,
    String phone,
    String member_level
) {
    public static CustomerResponse from(Customer c){
        return new CustomerResponse(
                c.getId(),
                c.getFullName(),
                c.getEmail(),
                c.getPhone(),
                String.valueOf(c.getMemberLevel())
        );
    }
}
