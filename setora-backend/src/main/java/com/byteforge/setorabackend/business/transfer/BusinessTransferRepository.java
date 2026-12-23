package com.byteforge.setorabackend.business.transfer;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BusinessTransferRepository extends JpaRepository<BusinessTransfer, Integer> {

    boolean existsByBusinessIdAndStatus(int businessId, TransferStatus status);

    @Query("""
            select t from BusinessTransfer t
            join fetch t.business
            join fetch t.fromUser
            join fetch t.toUser
            where t.id = :transferId
            """)
    Optional<BusinessTransfer> findWithPartiesById(int transferId);

    @Query("""
            select t from BusinessTransfer t
            join fetch t.business
            join fetch t.fromUser
            join fetch t.toUser
            where t.toUser.id = :userId and t.status = :status
            order by t.createdAt desc
            """)
    List<BusinessTransfer> findByToUserIdAndStatus(int userId, TransferStatus status);

    @Query("""
            select t from BusinessTransfer t
            join fetch t.business
            join fetch t.fromUser
            join fetch t.toUser
            where t.business.id = :businessId and t.status = :status
            """)
    Optional<BusinessTransfer> findPendingByBusinessId(int businessId, TransferStatus status);

    @Query("""
            select count(b) > 0 from Business b
            where b.owner.id = :userId and b.id <> :excludedBusinessId
            """)
    boolean ownsOtherBusiness(int userId, int excludedBusinessId);

    @Query("select count(e) > 0 from Employee e where e.user.id = :userId")
    boolean isEmployee(int userId);
}
